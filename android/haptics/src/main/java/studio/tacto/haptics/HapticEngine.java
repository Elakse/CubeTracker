package studio.tacto.haptics;

import android.annotation.TargetApi;
import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.Settings;
import android.util.Log;
import java.util.ArrayList;

/**
 * One output channel for the whole lab.
 * - Capability tiers: envelopes (Android 16+) > primitives (11+) > amplitude waveforms > on/off pulses.
 * - Priorities: an important phrase is never chopped by texture grains or hum refreshes.
 * - Grain gate: grains closer than the motor can render are merged, keeping the strongest.
 * - Hum: a continuous texture refreshed from the frame loop in short finite segments. If the frame loop
 *   stops (pause, scene change) the hum dies on its own within ~250 ms. Nothing repeats infinitely.
 * - Respects the system touch-feedback setting and the in-app mute on every submission.
 */
public final class HapticEngine {
    public enum Tier { ENVELOPE, PRIMITIVES, AMPLITUDE, ON_OFF, NONE }

    private static final String TAG = "TactoHaptics";
    private final Context context;
    private final Vibrator vibrator;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Object chainToken = new Object();
    private final boolean[] primSupported = new boolean[Prim.values().length];
    private final int[] primMs = new int[Prim.values().length];
    private final boolean envelopes, amplitude;
    private int envMinStep = Env.MIN_STEP;
    /** Device envelope limits (Android only guarantees ~1 s and a handful of points); long curves are split. */
    private int envMaxSize = 16, envMaxCp = 1000, envMaxDur = 1000;

    /** Single fixed strength trim: the lab always plays at full intensity (no user styles). */
    public static final float GAIN = 1.15f;
    private float intensity = 1f;
    public boolean enabled = true;
    /**
     * When true, events and grains cut an ongoing hum before playing. Android 13+ ignores new effects while a repeating
     * waveform plays ("ignored_for_ongoing"), so without this a click during a hum is lost. Off by default so Tacto
     * Lab keeps its tuned feel; component kits (Pulso) turn it on.
     */
    public boolean eventsInterruptHum = false;
    private boolean active;
    public long submissions;

    private long busyUntil;
    private int busyPriority;
    private long lastGrain;
    private float pendingGrain;
    private long humStart, humLen, humIssued;
    private float humI, humS;
    private int humPulse;
    private boolean humOn;

    public final Trace trace = new Trace();

    public HapticEngine(Context context) {
        this.context = context;
        this.sound = new Sound(context);
        Vibrator v;
        if (Build.VERSION.SDK_INT >= 31) {
            VibratorManager vm = context.getSystemService(VibratorManager.class);
            v = vm != null ? vm.getDefaultVibrator() : null;
        } else {
            v = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        }
        vibrator = v != null && v.hasVibrator() ? v : null;
        amplitude = vibrator != null && vibrator.hasAmplitudeControl();
        if (vibrator != null && Build.VERSION.SDK_INT >= 30) Api30.probe(vibrator, primSupported, primMs);
        for (Prim p : Prim.values()) if (primMs[p.ordinal()] <= 0) primMs[p.ordinal()] = p.fallbackMs;
        boolean env = false;
        if (vibrator != null && Build.VERSION.SDK_INT >= 36) {
            try {
                env = Api36.supported(vibrator);
                if (env) {
                    envMinStep = Math.max(Env.MIN_STEP, Api36.minStep(vibrator));
                    int[] lim = Api36.limits(vibrator);
                    if (lim[0] >= 3) envMaxSize = lim[0];
                    if (lim[1] >= envMinStep) envMaxCp = lim[1];
                    if (lim[2] >= 200) envMaxDur = lim[2];
                }
            }
            catch (RuntimeException e) { Log.w(TAG, "Envelope probe failed", e); }
        }
        envelopes = env;
    }

    // ---------------------------------------------------------------- state

    public Tier tier() {
        if (vibrator == null) return Tier.NONE;
        if (envelopes) return Tier.ENVELOPE;
        if (primSupported[Prim.CLICK.ordinal()]) return Tier.PRIMITIVES;
        return amplitude ? Tier.AMPLITUDE : Tier.ON_OFF;
    }

    public boolean systemEnabled() {
        return Settings.System.getInt(context.getContentResolver(), Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0;
    }

    public void setActive(boolean on) { active = on; if (!on) cancel(); }

    public boolean isActive() { return active; }

    private boolean allowed() { return active && enabled && intensity > 0f && vibrator != null && systemEnabled(); }

    /** Final motor strength, independent of sound. Default 1 preserves the lab's tuned output. */
    public void setIntensity(float value) {
        float next = Float.isFinite(value) ? Math.max(0f, Math.min(1f, value)) : 1f;
        if (intensity == next) return;
        intensity = next;
        // Release the old continuous waveform so the next frame uses the new amplitude.
        if (humOn || next == 0f) {
            if (vibrator != null) vibrator.cancel();
            humOn = false; humLevel = 0; busyUntil = 0; busyPriority = 0; pendingGrain = 0;
            handler.removeCallbacksAndMessages(humToken);
        }
    }

    public float getIntensity() { return intensity; }

    /** Composition primitives this vibrator supports (of {@link #primitivesTotal()}). */
    public int primitivesSupported() {
        int count = 0;
        for (boolean b : primSupported) if (b) count++;
        return count;
    }

    public int primitivesTotal() { return primSupported.length; }

    public boolean hasAmplitudeControl() { return amplitude; }

    /**
     * Lifecycle in one call. resume(): accept output and open the audio stream. pause(): stop the motor and the
     * audio immediately (pending chain tails and hum included) and release the stream. Call from onResume/onPause
     * (or the equivalent lifecycle events); nothing keeps vibrating or sounding while the host is not visible.
     */
    public void resume() { setActive(true); sound.start(); }

    public void pause() { setActive(false); sound.active = false; sound.stop(); }

    // ---------------------------------------------------------------- output API

    /** Synchronized sound: fed from the same calls that drive the motor. */
    public final Sound sound;

    /** Stops everything immediately, including scheduled chain tails and hum. */
    public void cancel() {
        sound.silence();
        handler.removeCallbacksAndMessages(chainToken);
        humOn = false; humLevel = 0; busyUntil = 0; busyPriority = 0; pendingGrain = 0;
        handler.removeCallbacksAndMessages(humToken);
        if (vibrator != null) vibrator.cancel();
    }

    /** Plays a phrase unless a more important one is still playing. */
    public void play(Fx fx) {
        if (fx == null || fx.isEmpty()) return;
        if (fx.env != null && envelopes && !fits(fx.env)) fx = split(fx);
        long now = SystemClock.uptimeMillis();
        if (now < busyUntil && fx.priority < busyPriority) return;
        sound.phrase(fx); // heard even when vibration is off
        if (!allowed()) { handler.removeCallbacksAndMessages(chainToken); if (vibrator != null) vibrator.cancel(); scheduleChain(fx, now, 0); return; }
        if (fx.priority >= 2) handler.removeCallbacksAndMessages(chainToken);
        if (eventsInterruptHum && humOn) { vibrator.cancel(); humOn = false; humLevel = 0; }
        int duration = emit(fx, now);
        if (duration > 0) {
            busyUntil = now + duration; busyPriority = fx.priority;
            humOn = false; humLevel = 0;
        }
        scheduleChain(fx, now, duration);
    }

    private void scheduleChain(Fx fx, long now, int duration) {
        if (fx.next == null) return;
        Fx next = fx.next;
        if (duration <= 0 && fx.env != null) duration = fx.env.sealed().duration();
        if (duration <= 0) for (Fx.Hit h : fx.hits) duration += h.prim.fallbackMs + h.delay;
        handler.postAtTime(() -> play(next), chainToken, now + duration + fx.nextDelay);
    }

    private boolean fits(Env env) { return Env.fits(env, envMaxSize, envMaxCp, envMaxDur); }

    /**
     * Turns a curve longer than the vibrator accepts into a chain of legal chunks played back to back.
     * Long segments are subdivided; each cut is made at the quietest point of the chunk's second half, so the
     * unavoidable drop to zero between chunks lands where the curve is already low (a spring's turnaround,
     * the bottom of a breath) and is not felt as a gap.
     */
    private Fx split(Fx fx) {
        Fx head = null, tail = null;
        for (Env e : Env.chunks(fx.env, envMaxSize, envMaxCp, envMaxDur, envMinStep)) {
            Fx part = Fx.env(e).priority(fx.priority);
            if (head == null) head = part; else { tail.next = part; tail.nextDelay = 0; }
            tail = part;
        }
        if (head == null) return fx;
        if (fx.next != null) { tail.next = fx.next; tail.nextDelay = fx.nextDelay; }
        return head;
    }

    /** A texture grain (tooth, fibre, sand). Merged when faster than minGapMs. */
    public void grain(Prim prim, float value, int minGapMs) {
        long now = SystemClock.uptimeMillis();
        if (now < busyUntil && busyPriority > 0) return;
        if (now - lastGrain < minGapMs) { pendingGrain = Math.max(pendingGrain, value); return; }
        float v = Math.max(value, pendingGrain);
        pendingGrain = 0; lastGrain = now;
        sound.grain(prim, v);
        if (!allowed()) return;
        Fx f = Fx.of(prim, v).priority(0);
        if (eventsInterruptHum && humOn) { vibrator.cancel(); humOn = false; humLevel = 0; }
        int d = emit(f, now);
        busyUntil = now + Math.min(d, 6); busyPriority = 0;
        humOn = false; humLevel = 0;
    }

    public void grain(Prim prim, float value) { grain(prim, value, 24); }

    /**
     * Continuous texture. Call every frame while it should sound; intensity 0 releases it.
     * pulseMs = 0 gives a steady tone; >= 40 gives a beating texture (purr, engine, rolling).
     */
    public void hum(float intensity, float sharpness, int pulseMs) {
        sound.loop(intensity, sharpness, pulseMs);
        if (!allowed()) return;
        long now = SystemClock.uptimeMillis();
        lastHumCall = now;
        int level = intensity < .04f ? 0 : intensity < .35f ? 1 : intensity < .6f ? 2 : intensity < .85f ? 3 : 4;
        if (level == 0) {
            if (humOn && now >= busyUntil) vibrator.cancel();
            humOn = false; humLevel = 0;
            return;
        }
        if (now < busyUntil && busyPriority >= 1) return;
        int pulse = pulseMs <= 0 ? 0 : Math.max(40, pulseMs);
        if (humOn && level == humLevel && pulse == humPulse) return; // already buzzing at this level: nothing to do
        if (!amplitude) { legacyHum(intensity, sharpness, pulse, now); return; }
        // A seamless buzz: a repeating amplitude waveform loops with no gaps until something replaces it.
        // Strength comes in four steps so it only restarts when the step actually changes.
        int amp = Math.max(1, Math.round(255 * Math.min(1f, LEVELS[level] * GAIN) * intensity));
        VibrationEffect e = pulse == 0
                ? VibrationEffect.createWaveform(new long[]{1000}, new int[]{amp}, 0)
                : VibrationEffect.createWaveform(new long[]{pulse / 2, pulse - pulse / 2}, new int[]{amp, Math.round(amp * .22f)}, 0);
        try { vibrate(e); } catch (RuntimeException ex) { return; }
        humOn = true; humLevel = level; humPulse = pulse; humStart = now; humIssued = now;
        busyUntil = now; busyPriority = 1;
        armWatchdog();
    }

    private static final float[] LEVELS = {0, .3f, .52f, .76f, 1f};
    private int humLevel;
    private long lastHumCall;
    private final Object humToken = new Object();

    /** The loop never outlives its caller: if a scene stops calling hum() it is cut within ~150 ms. */
    private void armWatchdog() {
        handler.removeCallbacksAndMessages(humToken);
        handler.postAtTime(this::watchdog, humToken, SystemClock.uptimeMillis() + 150);
    }

    private void watchdog() {
        if (!humOn) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastHumCall > 140) { if (now >= busyUntil) vibrator.cancel(); humOn = false; humLevel = 0; return; }
        handler.postAtTime(this::watchdog, humToken, now + 150);
    }

    /** Fallback without amplitude control: the old finite segments. */
    private void legacyHum(float intensity, float sharpness, int pulse, long now) {
        boolean expiring = !humOn || now >= humStart + humLen - 35;
        if (!expiring && now - humIssued < 70) return;
        humI = intensity; humS = sharpness; humPulse = pulse;
        Env e = Env.from(sharpness);
        if (pulse == 0) e.to(intensity, sharpness, envMinStep).hold(200).end(envMinStep);
        else { int half = pulse / 2, n = Math.max(2, Math.min(7, 240 / pulse)); for (int i = 0; i < n; i++) e.to(intensity, sharpness, half).to(intensity * .22f, sharpness, half); e.end(envMinStep); }
        int d = emit(Fx.env(e).priority(1), now);
        humStart = now; humIssued = now; humLen = d; humOn = true; humLevel = 0;
        busyUntil = now; busyPriority = 1;
    }

    // ---------------------------------------------------------------- rendering

    private int emit(Fx fx, long now) {
        try {
            VibrationEffect effect;
            int duration;
            if (fx.env != null && (envelopes || fx.alt == null || tier() == Tier.AMPLITUDE || tier() == Tier.ON_OFF)) {
                Env env = fx.env.scaled(GAIN).scaled(intensity).sealed();
                duration = env.duration();
                effect = envelopes ? Api36.envelope(env, envMinStep) : waveformFromEnv(env);
                trace.env(now, env);
            } else {
                Fx src = fx.env != null ? fx.alt : fx;
                if (src == null || src.hits.isEmpty()) return 0;
                if (primSupported[Prim.CLICK.ordinal()] && Build.VERSION.SDK_INT >= 30) {
                    ArrayList<Fx.Hit> resolved = new ArrayList<>();
                    duration = 0;
                    for (Fx.Hit h : src.hits) {
                        Prim p = supported(h.prim);
                        float s = p.scale(h.value, GAIN) * intensity;
                        resolved.add(new Fx.Hit(p, s, h.delay));
                        duration += h.delay;
                        trace.hit(now + duration, s, p.sharp, primMs[p.ordinal()]);
                        duration += primMs[p.ordinal()];
                    }
                    effect = Api30.compose(resolved);
                } else {
                    duration = 0;
                    ArrayList<Long> times = new ArrayList<>();
                    ArrayList<Integer> amps = new ArrayList<>();
                    for (Fx.Hit h : src.hits) {
                        float s = h.prim.scale(h.value, GAIN) * intensity;
                        times.add((long) Math.max(1, h.delay)); amps.add(0);
                        times.add((long) h.prim.fallbackMs); amps.add(Math.max(1, Math.min(255, Math.round(s * 255))));
                        duration += h.delay;
                        trace.hit(now + duration, s, h.prim.sharp, h.prim.fallbackMs);
                        duration += h.prim.fallbackMs;
                    }
                    effect = waveform(times, amps);
                }
            }
            vibrate(effect);
            return duration;
        } catch (RuntimeException e) {
            Log.w(TAG, "Effect rejected; using a fallback", e);
            if (fx.env != null && amplitude) {
                try { Env env = fx.env.scaled(GAIN).scaled(intensity).sealed(); vibrate(waveformFromEnv(env)); return env.duration(); } catch (RuntimeException ignored) { }
            }
            try { vibrate(VibrationEffect.createOneShot(14, intensity == 1f ? VibrationEffect.DEFAULT_AMPLITUDE : Math.max(1, Math.round(255 * intensity)))); } catch (RuntimeException ignored) { }
            return 14;
        }
    }

    private Prim supported(Prim p) {
        Prim cur = p;
        for (int i = 0; i < 3 && !primSupported[cur.ordinal()]; i++) cur = cur.substitute();
        return primSupported[cur.ordinal()] ? cur : Prim.CLICK;
    }

    private VibrationEffect waveformFromEnv(Env env) {
        ArrayList<Long> times = new ArrayList<>();
        ArrayList<Integer> amps = new ArrayList<>();
        float prev = 0;
        for (float[] p : env.points) {
            int steps = Math.max(1, Math.round(p[2] / 10f));
            for (int i = 1; i <= steps; i++) {
                float v = prev + (p[0] - prev) * i / steps;
                times.add((long) Math.round(p[2] / steps));
                amps.add(v <= .01f ? 0 : Math.max(1, Math.min(255, Math.round((float) Math.pow(v, .7f) * 255))));
            }
            prev = p[0];
        }
        return waveform(times, amps);
    }

    private VibrationEffect waveform(ArrayList<Long> times, ArrayList<Integer> amps) {
        long[] t = new long[times.size()];
        for (int i = 0; i < t.length; i++) t[i] = times.get(i);
        if (amplitude) {
            int[] a = new int[amps.size()];
            for (int i = 0; i < a.length; i++) a[i] = amps.get(i);
            return VibrationEffect.createWaveform(t, a, -1);
        }
        // On/off motors: keep only the stronger segments, merged into pulses.
        boolean on = false; long acc = 0;
        ArrayList<Long> out = new ArrayList<>();
        for (int i = 0; i < t.length; i++) {
            boolean seg = amps.get(i) > 90;
            if (seg != on) { out.add(acc); acc = 0; on = seg; }
            acc += t[i];
        }
        out.add(acc);
        if (out.size() < 2) out.add(1L);
        long[] r = new long[out.size()];
        for (int i = 0; i < r.length; i++) r[i] = out.get(i);
        return VibrationEffect.createWaveform(r, -1);
    }

    private void vibrate(VibrationEffect effect) {
        submissions++;
        if (Build.VERSION.SDK_INT >= 33) {
            vibrator.vibrate(effect, new VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_TOUCH).build());
        } else {
            vibrator.vibrate(effect, new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        }
    }

    // ---------------------------------------------------------------- API-guarded helpers

    @TargetApi(30)
    private static final class Api30 {
        // ids are the Composition.PRIMITIVE_* constants carried by Prim; lint cannot see through the array.
        @android.annotation.SuppressLint("WrongConstant")
        static void probe(Vibrator v, boolean[] supported, int[] ms) {
            Prim[] all = Prim.values();
            int[] ids = new int[all.length];
            for (int i = 0; i < all.length; i++) ids[i] = all[i].id;
            boolean[] s = v.arePrimitivesSupported(ids);
            System.arraycopy(s, 0, supported, 0, Math.min(s.length, supported.length));
            if (Build.VERSION.SDK_INT >= 31) Api31.durations(v, ids, ms);
        }

        /** Hits already resolved to supported primitives and final scales. */
        static VibrationEffect compose(ArrayList<Fx.Hit> hits) {
            VibrationEffect.Composition c = VibrationEffect.startComposition();
            for (Fx.Hit h : hits) c.addPrimitive(h.prim.id, Math.max(0f, Math.min(1f, h.value)), h.delay);
            return c.compose();
        }
    }

    @TargetApi(31)
    private static final class Api31 {
        @android.annotation.SuppressLint("WrongConstant")
        static void durations(Vibrator v, int[] ids, int[] ms) {
            int[] d = v.getPrimitiveDurations(ids);
            for (int i = 0; i < Math.min(d.length, ms.length); i++) ms[i] = d[i];
        }
    }

    @TargetApi(36)
    private static final class Api36 {
        static boolean supported(Vibrator v) { return v.areEnvelopeEffectsSupported(); }

        static int minStep(Vibrator v) { return (int) v.getEnvelopeEffectInfo().getMinControlPointDurationMillis(); }

        /** {max control points, max ms per control point, max total ms}. */
        static int[] limits(Vibrator v) {
            android.os.vibrator.VibratorEnvelopeEffectInfo i = v.getEnvelopeEffectInfo();
            return new int[]{i.getMaxSize(), (int) Math.min(Integer.MAX_VALUE, i.getMaxControlPointDurationMillis()), (int) Math.min(Integer.MAX_VALUE, i.getMaxDurationMillis())};
        }

        static VibrationEffect envelope(Env env, int minStep) {
            VibrationEffect.BasicEnvelopeBuilder b = new VibrationEffect.BasicEnvelopeBuilder();
            b.setInitialSharpness(env.initialSharp);
            for (float[] p : env.points) b.addControlPoint(p[0], p[1], Math.max(minStep, (long) p[2]));
            return b.build();
        }
    }

    /** Small ring buffer of what was actually sent, drawn as a live seismograph. */
    public static final class Trace {
        public static final int SIZE = 160;
        public final long[] at = new long[SIZE];
        public final float[] value = new float[SIZE], sharp = new float[SIZE];
        public final int[] length = new int[SIZE];
        public final boolean[] continuous = new boolean[SIZE];
        public int head;

        void hit(long t, float v, float s, int ms) { push(t, v, s, ms, false); }

        void env(long start, Env env) {
            long t = start; float prev = 0;
            for (float[] p : env.points) {
                int steps = Math.max(1, Math.round(p[2] / 20f));
                for (int i = 1; i <= steps; i++) {
                    float v = prev + (p[0] - prev) * i / steps;
                    push(t, v, p[1], Math.round(p[2] / steps), true);
                    t += Math.round(p[2] / steps);
                }
                prev = p[0];
            }
        }

        private void push(long t, float v, float s, int ms, boolean c) {
            head = (head + 1) % SIZE;
            at[head] = t; value[head] = v; sharp[head] = s; length[head] = ms; continuous[head] = c;
        }
    }
}
