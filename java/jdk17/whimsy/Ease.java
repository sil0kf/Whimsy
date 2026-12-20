package jdk17.whimsy;

/** Easing curves for burst/ring/explosion animation (visual only, physics untouched). */
final class Ease {
    private Ease() {
    }

    static float clamp01(float t) {
        return t < 0f ? 0f : t > 1f ? 1f : t;
    }

    /** 1 - (1-t)^2: fast start, soft arrival. */
    static float outQuad(float t) {
        float u = 1f - clamp01(t);
        return 1f - u * u;
    }

    /** 1 - (1-t)^3. */
    static float outCubic(float t) {
        float u = 1f - clamp01(t);
        return 1f - u * u * u;
    }

    /** 1 - (1-t)^5: sharp launch, long gentle settle. */
    static float outQuint(float t) {
        float u = 1f - clamp01(t);
        float u2 = u * u;
        return 1f - u2 * u2 * u;
    }

    /** Smoothstep: gentle at both ends. */
    static float smooth(float t) {
        float x = clamp01(t);
        return x * x * (3f - 2f * x);
    }

    /** Overshoots past 1 near the end, then settles (shockwave pop). */
    static float outBack(float t) {
        float x = clamp01(t);
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float u = x - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    }
}
