package com.collidingplanets.sky;

/** Small curve helpers. */
public final class Smooth {
    private Smooth() {
    }

    public static double clamp(double x) {
        return x < 0.0 ? 0.0 : Math.min(x, 1.0);
    }

    /** 0 below a, 1 above b, a soft S-curve between. */
    public static double step(double a, double b, double x) {
        double t = clamp((x - a) / (b - a));
        return t * t * (3.0 - 2.0 * t);
    }

    public static double lerp(double t, double a, double b) {
        return a + (b - a) * t;
    }

    /** A smooth curve through the given points that never overshoots (monotone cubic). */
    public static double curve(double x, double[] xs, double[] ys) {
        int last = xs.length - 1;
        if (x <= xs[0]) {
            return ys[0];
        }
        if (x >= xs[last]) {
            return ys[last];
        }
        int i = 0;
        while (x > xs[i + 1]) {
            i++;
        }
        double h = xs[i + 1] - xs[i];
        double t = (x - xs[i]) / h;
        double a = tangent(i, xs, ys) * h;
        double b = tangent(i + 1, xs, ys) * h;
        double t2 = t * t;
        double t3 = t2 * t;
        return ys[i] * (2 * t3 - 3 * t2 + 1) + a * (t3 - 2 * t2 + t) + ys[i + 1] * (3 * t2 - 2 * t3) + b * (t3 - t2);
    }

    private static double tangent(int i, double[] xs, double[] ys) {
        if (i == 0) {
            return slope(0, xs, ys);
        }
        if (i == xs.length - 1) {
            return slope(i - 1, xs, ys);
        }
        double a = slope(i - 1, xs, ys);
        double b = slope(i, xs, ys);
        return a * b <= 0.0 ? 0.0 : 2.0 * a * b / (a + b);
    }

    private static double slope(int i, double[] xs, double[] ys) {
        return (ys[i + 1] - ys[i]) / (xs[i + 1] - xs[i]);
    }
}
