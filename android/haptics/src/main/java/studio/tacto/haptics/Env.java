package studio.tacto.haptics;

import java.util.ArrayList;

/**
 * A continuous vibration described by its envelope: intensity (strength) and sharpness (crisp vs round)
 * over time. Plays natively on Android 16+ envelope-capable vibrators; elsewhere it is rendered as an
 * amplitude waveform (sharpness is then lost, rhythm and dynamics are kept).
 */
public final class Env {
    public static final int MIN_STEP = 20;
    final float initialSharp;
    final ArrayList<float[]> points = new ArrayList<>(); // {intensity, sharpness, ms}

    private Env(float initialSharp) { this.initialSharp = clamp(initialSharp); }

    public static Env from(float sharpness) { return new Env(sharpness); }

    /** Transition to intensity/sharpness in ms (at least 20 ms, the platform guarantee). */
    public Env to(float intensity, float sharpness, int ms) {
        points.add(new float[]{clamp(intensity), clamp(sharpness), Math.max(MIN_STEP, ms)});
        return this;
    }

    /** Hold the current level for ms. */
    public Env hold(int ms) {
        float[] last = last();
        return to(last[0], last[1], ms);
    }

    /** Fade to silence (required ending). */
    public Env end(int ms) { return to(0, last()[1], ms); }

    /** Damped oscillation of intensity: a wobble, ring or purr. */
    public Env wobble(float peak, float sharpness, int halfPeriodMs, int halfCycles, float decay, float troughRatio) {
        float a = peak;
        for (int i = 0; i < halfCycles; i++) {
            to(i % 2 == 0 ? a : a * troughRatio, sharpness, halfPeriodMs);
            a *= decay;
        }
        return this;
    }

    float[] last() { return points.isEmpty() ? new float[]{0, initialSharp, 0} : points.get(points.size() - 1); }

    /** Intensity at time ms (linear between points), for visuals that must follow the vibration exactly. */
    public float valueAt(float ms) {
        float t = 0, prev = 0;
        for (float[] p : points) {
            if (ms <= t + p[2]) return prev + (p[0] - prev) * Math.max(0, ms - t) / p[2];
            t += p[2]; prev = p[0];
        }
        return 0;
    }

    public int duration() {
        int d = 0;
        for (float[] p : points) d += (int) p[2];
        return d;
    }

    boolean valid() { return !points.isEmpty() && last()[0] == 0f; }

    Env sealed() { return valid() ? this : end(MIN_STEP); }

    Env scaled(float gain) {
        Env e = new Env(initialSharp);
        for (float[] p : points) e.points.add(new float[]{Math.min(1f, p[0] * gain), p[1], p[2]});
        return e;
    }

    /** Whether a curve is within a vibrator's envelope limits. */
    public static boolean fits(Env env, int maxSize, int maxCp, int maxDur) {
        Env e = env.scaled(1).sealed();
        if (e.points.size() > maxSize || e.duration() > maxDur) return false;
        for (float[] p : e.points) if (p[2] > maxCp) return false;
        return true;
    }

    /**
     * Splits a curve longer than the vibrator accepts into legal chunks to play back to back. Long segments
     * are subdivided; each cut is made at the quietest point of the chunk's second half, so the drop to zero
     * that every chunk needs lands where the curve is already low (a spring's turnaround, the bottom of a
     * breath) and is not felt as a gap.
     */
    public static ArrayList<Env> chunks(Env source, int maxSize, int maxCp, int maxDur, int minStep) {
        Env src = source.scaled(1).sealed();
        ArrayList<float[]> pts = new ArrayList<>();
        float prevI = 0;
        for (float[] p : src.points) {
            int parts = (int) Math.ceil(p[2] / (float) maxCp);
            for (int k = 1; k <= parts; k++) pts.add(new float[]{prevI + (p[0] - prevI) * k / parts, p[1], p[2] / parts});
            prevI = p[0];
        }
        int maxPts = Math.max(2, maxSize - 2), maxMs = maxDur - 2 * minStep;
        ArrayList<Env> out = new ArrayList<>();
        int i = 0;
        float startI = 0, startS = src.initialSharp;
        while (i < pts.size()) {
            int j = i, ms = 0;
            while (j < pts.size() && j - i < maxPts && ms + Math.max(minStep, pts.get(j)[2]) <= maxMs) { ms += Math.max(minStep, pts.get(j)[2]); j++; }
            if (j == i) j = i + 1;
            int cut = j;
            if (j < pts.size()) {
                float best = 2;
                for (int q = i + (j - i) / 2; q < j; q++) if (pts.get(q)[0] <= best) { best = pts.get(q)[0]; cut = q + 1; }
            }
            Env e = new Env(startS);
            if (startI > .02f) e.to(startI, startS, minStep);
            for (int q = i; q < cut; q++) { float[] p = pts.get(q); e.to(p[0], p[1], Math.max(minStep, Math.round(p[2]))); }
            float[] last = pts.get(cut - 1);
            if (last[0] > 0) e.end(minStep);
            out.add(e);
            startI = last[0]; startS = last[1];
            i = cut;
        }
        return out;
    }

    static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }
}
