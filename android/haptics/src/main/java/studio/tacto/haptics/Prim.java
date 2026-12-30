package studio.tacto.haptics;

import android.annotation.SuppressLint;
import android.os.VibrationEffect;

/**
 * Vocabulary of short haptic "atoms" (Android composition primitives).
 * floor: lowest scale that is still clearly felt on an LRA (below it the effect is wasted).
 * sharp: perceived crispness 0..1, used by the trace and by fallbacks.
 * fallbackMs: pulse length when the device only supports amplitude/on-off waveforms.
 * substitute: closest primitive when this one is unsupported.
 */
@SuppressLint("InlinedApi") // ids are compile-time constants; support is probed at runtime (API 30+)
public enum Prim {
    CLICK(VibrationEffect.Composition.PRIMITIVE_CLICK, .30f, .85f, 12),
    THUD(VibrationEffect.Composition.PRIMITIVE_THUD, .42f, .10f, 30),
    SPIN(VibrationEffect.Composition.PRIMITIVE_SPIN, .40f, .40f, 70),
    QUICK_RISE(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, .32f, .60f, 55),
    SLOW_RISE(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, .32f, .35f, 140),
    QUICK_FALL(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, .32f, .55f, 45),
    TICK(VibrationEffect.Composition.PRIMITIVE_TICK, .42f, 1f, 7),
    LOW_TICK(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, .55f, .20f, 10);

    /** VibrationEffect.Composition PRIMITIVE_* id (stable platform constants). */
    public final int id;
    public final float floor, sharp;
    public final int fallbackMs;

    Prim(int id, float floor, float sharp, int fallbackMs) {
        this.id = id; this.floor = floor; this.sharp = sharp; this.fallbackMs = fallbackMs;
    }

    Prim substitute() {
        return switch (this) {
            case LOW_TICK -> TICK;
            case THUD, SPIN, QUICK_RISE, SLOW_RISE, QUICK_FALL -> CLICK;
            default -> this;
        };
    }

    /** Maps a 0..1 design value to a scale that stays above the perception floor. */
    float scale(float v, float gain) {
        if (v <= 0) return 0;
        float s = floor + (1 - floor) * Math.min(1f, v * gain);
        return Math.min(1f, s);
    }
}
