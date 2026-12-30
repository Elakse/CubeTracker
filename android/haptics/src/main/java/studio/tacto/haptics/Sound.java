package studio.tacto.haptics;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.media.AudioFormat;
import android.media.AudioTrack;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Sound that follows the haptics, synthesized in real time (no audio files). HapticEngine calls it from the same
 * places that drive the motor, so every tick, knock, swell and buzz you feel is heard at the same instant.
 *
 * Each object has a Material: the body resonance of what you are touching (wood, glass, steel, rubber, paper,
 * water...). A hit is a small modal synthesis: a noise transient through the material's brightness plus three
 * decaying partials at the material's ratios (wood is dull and short, steel rings, glass is high and pure). The
 * primitive picks the register: TICK is a small high tap, CLICK a crisp knock, THUD the low body, sweeps are
 * whooshes. Envelopes become a tone/noise swell shaped by the same curve; hum() becomes a continuous voice whose
 * loudness and colour follow it frame by frame.
 *
 * Mixing runs on its own thread into a low-latency AudioTrack; the output is soft-clipped, finite and silent when
 * nothing plays. It never holds audio focus.
 *
 * Policy decides how it relates to the phone's settings:
 * - MEDIA (default, Tacto Lab): an experience sound, controlled by the media volume, heard even with vibration off.
 * - UI (component kits): an interface sound. Plays on the media stream (the volume buttons control it) and only when
 *   the system "touch sounds" setting is on and the ringer is in normal mode (silent and vibrate modes mute it).
 */
public final class Sound {
    public enum Policy { MEDIA, UI }

    private final Context context;
    private volatile Policy policy = Policy.MEDIA;
    private long checkedAt = -10_000;
    private volatile boolean systemAllows = true;

    /** context may be null (no system checks; only the MEDIA policy is meaningful then). */
    public Sound(Context context) { this.context = context == null ? null : context.getApplicationContext(); }

    public Policy policy() { return policy; }

    /** Switches policy; restarts the stream if it was running so the right audio usage is applied. */
    public synchronized void setPolicy(Policy p) {
        if (p == null || p == policy) return;
        boolean was = running;
        if (was) stop();
        policy = p;
        if (was) start();
    }

    /** Whether the phone's settings allow sound right now (always true for MEDIA). Re-read at most once a second. */
    public boolean systemAllows() {
        if (policy == Policy.MEDIA || context == null) return true;
        long now = SystemClock.uptimeMillis();
        if (now - checkedAt > 1000) {
            checkedAt = now;
            try {
                boolean touch = Settings.System.getInt(context.getContentResolver(), Settings.System.SOUND_EFFECTS_ENABLED, 1) != 0;
                AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
                systemAllows = touch && (am == null || am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL);
            } catch (RuntimeException e) { systemAllows = true; }
        }
        return systemAllows;
    }

    private boolean audible() { return active && systemAllows(); }

    /** What the object is made of. ratios = partial frequency ratios; noise = transient share; bright 0..1 = filter. */
    public static final class Material {
        final float pitch, decayMs, noise, bright, gain; final float[] ratios; final float loopHz, loopNoise;
        int kind = TONE;        // what the continuous voice (hum / envelope swell) is made of
        float glide;            // pitch glide of each hit: + rises (water drop), - falls (goo)
        Material grain;         // texture grains (creaks, teeth) can have their own body
        float attackMs;         // soft onset of each hit (0 = instant, Tacto's default). 2-4 ms removes the "click"
        float register = 1;     // how much the primitive shifts pitch/brightness/decay (1 = Tacto's default, 0 = same body for all)
        public Material(float pitch, float decayMs, float noise, float bright, float gain, float[] ratios, float loopHz, float loopNoise) {
            this.pitch = pitch; this.decayMs = decayMs; this.noise = noise; this.bright = bright; this.gain = gain; this.ratios = ratios; this.loopHz = loopHz; this.loopNoise = loopNoise;
        }
        /** Continuous voice: {@link #TONE}, {@link #ROLL}, {@link #BUBBLE} or {@link #NONE}. */
        public Material kind(int k) { kind = k; return this; }
        /** Pitch glide of each hit: + rises (water drop), - falls (goo). */
        public Material glide(float g) { glide = g; return this; }
        /** Separate body for texture grains (creaks, teeth). */
        public Material grain(Material g) { grain = g; return this; }
        /** Soft onset in ms for each hit; dull interface sounds use 2-4 ms. */
        public Material attack(float ms) { attackMs = Math.max(0, ms); return this; }
        /** 1 = primitives change the register (TICK high and short, THUD low); lower values keep one body for all. */
        public Material register(float r) { register = Math.max(0, Math.min(1, r)); return this; }
    }

    /** Continuous voice kinds. TONE: clean pitched hum. ROLL: low wooden rumble with grain crackle. BUBBLE: liquid blips. NONE: silent. */
    public static final int TONE = 0, ROLL = 1, BUBBLE = 2, NONE = 3;
    /** Partial ratio sets for common bodies. */
    public static final float[] PURE = {1, 2, 3};

    public static final float[] WOOD = {1, 2.57f, 4.9f}, METAL = {1, 2.76f, 5.4f}, GLASS = {1, 2.32f, 4.25f}, STRING = {1, 2, 3}, MEMBRANE = {1, 1.59f, 2.14f};
    public static final Material DEFAULT = new Material(420, 70, .5f, .55f, .8f, WOOD, 90, 0);

    private static final int RATE = 48000, BLOCK = 256;
    private final ConcurrentLinkedQueue<Voice> incoming = new ConcurrentLinkedQueue<>();
    private final ArrayList<Voice> voices = new ArrayList<>();
    private volatile Material material = DEFAULT;
    private volatile boolean running;
    public volatile boolean active;  // only the open object sounds (not gallery previews)
    private volatile long frame;     // output frames written so far
    // the continuous voice (hum), written from the UI thread, smoothed in the mixer
    private volatile float loopTarget, loopSharp, loopPulseHz;
    private volatile long loopFed;
    private float loopAmp, loopPhase, loopPulsePhase, lp1, lp2;
    private AudioTrack track;
    private Thread thread;
    private int seed = 0x1234567;

    public void setMaterial(Material m) { material = m == null ? DEFAULT : m; }

    private volatile float volume = 1f;
    /** Master volume 0..1 applied after the soft clip. 1 (default) leaves the output untouched. */
    public void setVolume(float v) { volume = Float.isNaN(v) ? 1f : Math.max(0f, Math.min(1f, v)); }
    public float volume() { return volume; }

    public synchronized void start() {
        if (running) return;
        try {
            int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            AudioTrack.Builder b = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(policy == Policy.UI ? AudioAttributes.USAGE_MEDIA : AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(Math.max(min, BLOCK * 2 * 4))
                    .setTransferMode(AudioTrack.MODE_STREAM);
            b.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY);
            track = b.build();
            track.play();
        } catch (RuntimeException e) { track = null; return; }
        running = true;
        thread = new Thread(this::mix, "tacto-sound");
        thread.setPriority(Thread.MAX_PRIORITY);
        thread.start();
    }

    public synchronized void stop() {
        running = false;
        if (thread != null) { try { thread.join(300); } catch (InterruptedException ignored) { } thread = null; }
        if (track != null) { try { track.stop(); track.release(); } catch (RuntimeException ignored) { } track = null; }
        incoming.clear();
    }

    public void silence() { loopTarget = 0; incoming.clear(); clearRequested = true; }
    private volatile boolean clearRequested;

    // ------------------------------------------------------------------ requests (UI thread)

    /** A whole haptic phrase: each primitive at its own offset (same timing rule as Fx: gap after the previous). */
    void phrase(Fx fx) {
        if (!audible()) return;
        if (fx.env != null) { env(fx.env); return; }
        int t = 0;
        for (int i = 0; i < fx.hits.size(); i++) {
            Fx.Hit h = fx.hits.get(i);
            if (i > 0) t += fx.hits.get(i - 1).prim.fallbackMs + h.delay;
            hit(h.prim, h.value, t);
        }
    }

    void grain(Prim p, float v) {
        Material m = material;
        if (m.grain != null) hit(p, v, 0, m.grain, .85f + .35f * v); else hit(p, v, 0, m, 1);
    }

    void hit(Prim p, float v, int delayMs) { hit(p, v, delayMs, material, 1); }

    void hit(Prim p, float v, int delayMs, Material m, float pitchMul) {
        if (v <= 0 || !audible()) return;
        Voice x = new Voice();
        x.start = frame + (long) delayMs * RATE / 1000;
        x.m = m;
        float g = m.gain * (.25f + .75f * Math.min(1, v));
        switch (p) {
            case TICK -> { x.f = m.pitch * 2.1f; x.decay = m.decayMs * .35f; x.amp = g * .5f; x.noise = m.noise; x.bright = Math.min(1, m.bright + .2f); }
            case CLICK -> { x.f = m.pitch * 1.3f; x.decay = m.decayMs * .7f; x.amp = g * .85f; x.noise = m.noise; x.bright = m.bright; }
            case LOW_TICK -> { x.f = m.pitch * .75f; x.decay = m.decayMs * .55f; x.amp = g * .65f; x.noise = m.noise * .7f; x.bright = m.bright * .6f; }
            case THUD -> { x.f = Math.max(45, m.pitch * .4f); x.decay = m.decayMs * 1.4f + 40; x.amp = g; x.noise = m.noise * .5f; x.bright = m.bright * .3f; }
            case SPIN, QUICK_RISE, QUICK_FALL, SLOW_RISE -> {
                x.sweep = p == Prim.QUICK_FALL ? -1 : 1;
                x.len = p == Prim.SLOW_RISE ? .22f : p == Prim.SPIN ? .2f : .09f;
                x.f = m.pitch * (p == Prim.SLOW_RISE ? .6f : 1f); x.amp = g * .55f; x.noise = m.noise; x.bright = m.bright;
                x.decay = x.len * 1000;
            }
        }
        if (m.register < 1 && x.sweep == 0) {
            float r = m.register;
            x.f = m.pitch * (1 + (x.f / m.pitch - 1) * r);
            x.decay = m.decayMs * (1 + (x.decay / Math.max(1, m.decayMs) - 1) * r);
            x.bright = m.bright + (x.bright - m.bright) * r;
        }
        x.f *= pitchMul;
        incoming.add(x);
    }

    /** An envelope becomes a swell with the same contour; sharpness brightens it. */
    void env(Env e) {
        if (!audible()) return;
        Env s = e.sealed();
        Voice x = new Voice();
        x.start = frame; x.m = material; x.curve = s; x.len = s.duration() / 1000f; x.amp = material.gain * .7f;
        incoming.add(x);
    }

    /** Continuous voice: call every frame; 0 releases. */
    void loop(float intensity, float sharpness, int pulseMs) {
        if (!audible()) { loopTarget = 0; return; }
        loopTarget = Math.max(0, Math.min(1, intensity));
        loopSharp = sharpness;
        loopPulseHz = pulseMs > 0 ? 1000f / pulseMs : 0;
        loopFed = System.nanoTime();
    }

    // ------------------------------------------------------------------ mixer thread

    private final class Voice {
        Material m; long start; float f, decay, amp, noise, bright, len; int sweep; Env curve;
        float t, ph1, ph2, ph3, lp, bp; boolean done;
        final Gen gen = new Gen();

        float next() {
            if (curve != null) return swell();
            if (sweep != 0) return whoosh();
            float dt = 1f / RATE;
            float k = (float) Math.exp(-t * 1000 / Math.max(5, decay));
            if (k < .0008f) { done = true; return 0; }
            float[] r = m.ratios;
            float f = this.f * (1 + m.glide * (1 - (float) Math.exp(-t * 1000 / Math.max(5, decay * .6f))));
            ph1 += 6.2832f * f * r[0] * dt; ph2 += 6.2832f * f * r[1] * dt; ph3 += 6.2832f * f * r[2] * dt;
            float k2 = k * k, tone = (float) (Math.sin(ph1) + .5f * k * Math.sin(ph2) + .28f * k2 * Math.sin(ph3)) / 1.6f;
            // transient: a few ms of noise through a one-pole filter set by brightness
            float tr = (float) Math.exp(-t * 1000 / 4);
            lp += (rnd() - lp) * (.05f + .9f * bright);
            float n = lp * tr;
            t += dt;
            float atk = m.attackMs > 0 ? Math.min(1f, (t - dt) * 1000f / m.attackMs) : 1f;
            return atk * amp * ((1 - noise) * tone * k + noise * n * 1.6f + .15f * n * k);
        }

        float whoosh() {
            float dt = 1f / RATE, u = t / len;
            if (u >= 1) { done = true; return 0; }
            float env = (float) Math.sin(Math.PI * u);
            float c = sweep > 0 ? .02f + .25f * u : .27f - .25f * u; // filter coefficient sweeps with the motion
            lp += (rnd() - lp) * c * (.4f + bright);
            bp += (lp - bp) * .5f;
            ph1 += 6.2832f * f * (sweep > 0 ? .7f + .6f * u : 1.3f - .6f * u) * dt;
            t += dt;
            return amp * env * (noise * (lp - bp) * 2.2f + (1 - noise) * .5f * (float) Math.sin(ph1));
        }

        float swell() {
            float dt = 1f / RATE;
            if (t >= len) { done = true; return 0; }
            float ms = t * 1000, i = curve.valueAt(ms), s = sharpAt(ms);
            t += dt;
            return amp * i * gen.next(m, i, s);
        }

        private float sharpAt(float ms) {
            float acc = 0, s = curve.initialSharp;
            for (float[] p : curve.points) { if (acc + p[2] >= ms) { return s + (p[1] - s) * Math.max(0, ms - acc) / Math.max(1, p[2]); } acc += p[2]; s = p[1]; }
            return s;
        }
    }

    /** The continuous voice, by material kind. One instance per swell, one for hum(). */
    private final class Gen {
        float ph, lp1, lp2, crack, crackEnv, crackLp;
        final float[] bf = new float[4], bph = new float[4], bt = new float[4], ba = new float[4];

        float next(Material m, float intensity, float s) {
            switch (m.kind) {
                case NONE: return 0;
                case ROLL: { // low brown rumble + a little body resonance + sparse wood-grain crackle
                    float n = rnd();
                    lp1 += (n - lp1) * .02f; lp2 += (lp1 - lp2) * .025f;
                    ph += 6.2832f * m.loopHz / RATE; if (ph > 6.2832f) ph -= 6.2832f;
                    if (rnd() * .5f + .5f < (25 + 70 * intensity) / RATE) crackEnv = .5f + .5f * (rnd() * .5f + .5f);
                    crackEnv *= .985f;
                    crackLp += (rnd() * crackEnv - crackLp) * .35f;
                    return lp2 * 7f * (.8f + .4f * lp1 * 4) + .18f * (float) Math.sin(ph) * (.6f + lp2 * 6) + crackLp * .35f;
                }
                case BUBBLE: { // liquid: random little blips gliding up in pitch, overlapping like a burble
                    if (rnd() * .5f + .5f < (6 + 22 * intensity) / RATE) {
                        for (int k = 0; k < 4; k++) if (ba[k] < .01f) { bf[k] = m.loopHz * (.7f + 1.6f * (rnd() * .5f + .5f)); bph[k] = 0; bt[k] = 0; ba[k] = .5f + .5f * (rnd() * .5f + .5f); break; }
                    }
                    float sum = 0;
                    for (int k = 0; k < 4; k++) {
                        if (ba[k] < .01f) continue;
                        bt[k] += 1f / RATE;
                        float g = 1 + (m.glide >= 0 ? .9f : -.4f) * (1 - (float) Math.exp(-bt[k] * 60));
                        bph[k] += 6.2832f * bf[k] * g / RATE;
                        ba[k] *= .9993f;
                        sum += ba[k] * (float) Math.sin(bph[k]) * (float) Math.min(1, bt[k] * 400);
                    }
                    return sum * .6f;
                }
                default: { // TONE: warm, clean hum; sharpness adds a touch of harmonics and lifts the pitch slightly
                    float hz = m.loopHz * (.92f + .25f * s);
                    ph += 6.2832f * hz / RATE; if (ph > 6.2832f * 6) ph -= 6.2832f * 6;
                    return (float) (Math.sin(ph) + (.2f + .25f * s) * Math.sin(2 * ph) + .1f * s * Math.sin(3 * ph)) * .75f;
                }
            }
        }
    }

    private final Gen loopGen = new Gen();

    private float rnd() { seed = seed * 1103515245 + 12345; return ((seed >>> 8) & 0xFFFF) / 32768f - 1; }

    private void mix() {
        short[] out = new short[BLOCK];
        float[] acc = new float[BLOCK];
        while (running) {
            if (clearRequested) { voices.clear(); clearRequested = false; }
            Voice v;
            while ((v = incoming.poll()) != null) voices.add(v);
            long f0 = frame;
            boolean fed = System.nanoTime() - loopFed < 130_000_000L; // scene stopped calling -> release
            float target = fed ? loopTarget : 0;
            Material m = material;
            for (int i = 0; i < BLOCK; i++) {
                float sum = 0;
                for (int j = 0; j < voices.size(); j++) {
                    Voice x = voices.get(j);
                    if (x.done || f0 + i < x.start) continue;
                    sum += x.next();
                }
                // continuous voice: smoothed loudness, tone + filtered noise coloured by sharpness, optional pulse
                loopAmp += (target - loopAmp) * (target > loopAmp ? .004f : .0015f);
                if (loopAmp > .0005f) {
                    float body = loopGen.next(m, loopAmp, loopSharp);
                    float pulse = 1;
                    if (loopPulseHz > 0) { loopPulsePhase += 6.2832f * loopPulseHz / RATE; pulse = .35f + .65f * (float) Math.max(0, Math.sin(loopPulsePhase)); }
                    sum += .45f * m.gain * loopAmp * pulse * body;
                }
                acc[i] = sum;
            }
            for (int j = voices.size() - 1; j >= 0; j--) if (voices.get(j).done) voices.remove(j);
            float vol = volume;
            for (int i = 0; i < BLOCK; i++) {
                float y = (float) Math.tanh(acc[i] * .9f) * .85f; // soft clip: loud never harsh
                out[i] = (short) (y * vol * 32767);
            }
            AudioTrack t = track;
            if (t == null) break;
            t.write(out, 0, BLOCK); // blocks: paces the loop at the audio rate
            frame = f0 + BLOCK;
        }
    }
}
