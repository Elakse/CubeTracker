package studio.tacto.haptics;

import java.util.ArrayList;

/**
 * A finite haptic phrase: a sequence of primitives with gaps, or an envelope, optionally followed
 * by another phrase after a delay (chains are cancelled together on pause / scene change).
 */
public final class Fx {
    static final class Hit {
        final Prim prim; final float value; final int delay;
        Hit(Prim prim, float value, int delay) { this.prim = prim; this.value = value; this.delay = delay; }
    }

    final ArrayList<Hit> hits = new ArrayList<>();
    Env env;
    Fx alt;          // primitive version used when an envelope is not natively supported
    Fx next;         // chained phrase
    int nextDelay;
    int priority = 2;

    private Fx() {}

    public static Fx of(Prim prim, float value) { return new Fx().then(prim, value, 0); }

    public static Fx empty() { return new Fx(); }

    public static Fx env(Env env) { Fx f = new Fx(); f.env = env; return f; }

    /** Adds a primitive after delayMs of silence (counted from the end of the previous one). */
    public Fx then(Prim prim, float value, int delayMs) {
        if (value > 0) hits.add(new Hit(prim, value, Math.max(0, delayMs)));
        return this;
    }

    /** A burst of n hits with geometric gap/value evolution (rattles, aftershocks, cascades). */
    public Fx train(Prim prim, int n, float value, float valueRatio, int gap, float gapRatio) {
        float v = value, g = gap;
        for (int i = 0; i < n; i++) {
            then(prim, v, hits.isEmpty() && i == 0 ? 0 : Math.round(g));
            v *= valueRatio; g *= gapRatio;
        }
        return this;
    }

    public Fx orElse(Fx primitiveVersion) { alt = primitiveVersion; return this; }

    public Fx after(int delayMs, Fx then) {
        Fx tail = this;
        while (tail.next != null) tail = tail.next;
        tail.next = then; tail.nextDelay = Math.max(0, delayMs);
        return this;
    }

    /** 0 = texture grain, 1 = hum, 2 = event (default), 3 = climax that nothing interrupts. */
    public Fx priority(int p) { priority = p; return this; }

    boolean isEmpty() { return hits.isEmpty() && env == null; }
}
