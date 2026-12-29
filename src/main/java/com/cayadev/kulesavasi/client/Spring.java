package com.cayadev.kulesavasi.client;

/** Sönümlü yay: kare hızından bağımsız, küçük adımlarla ilerler. */
final class Spring {
    private final double stiffness;
    private final double damping;
    private double at;
    private double speed;

    Spring(double stiffness, double damping) {
        this.stiffness = stiffness;
        this.damping = damping;
    }

    /** Tek itişin yaklaşık olarak {@code peak} tepe noktasına çıkmasını sağlayan hız. */
    void kick(double peak) {
        speed += peak * Math.sqrt(stiffness) * 2.2;
    }

    void toward(double target, double seconds) {
        double left = seconds;
        while (left > 0) {
            double step = Math.min(left, 0.004);
            speed += ((target - at) * stiffness - speed * damping) * step;
            at += speed * step;
            left -= step;
        }
    }

    float get() {
        return (float) at;
    }

    void reset() {
        at = 0;
        speed = 0;
    }
}
