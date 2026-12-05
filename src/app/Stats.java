package app;

import org.apache.commons.math3.distribution.TDistribution;

/** Допоміжні статистичні функції для обробки результатів прогонів. */
public final class Stats {
    private Stats() {}

    public static double mean(double[] x) {
        double s = 0;
        for (double v : x) s += v;
        return s / x.length;
    }

    /** Вибіркове середнє квадратичне відхилення. */
    public static double sd(double[] x) {
        double m = mean(x), s = 0;
        for (double v : x) s += (v - m) * (v - m);
        return x.length > 1 ? Math.sqrt(s / (x.length - 1)) : 0;
    }

    /** Півширина 95 % довірчого інтервалу для середнього (розподіл Стьюдента). */
    public static double half95(double[] x) {
        int n = x.length;
        if (n < 2) return 0;
        double t = new TDistribution(n - 1).inverseCumulativeProbability(0.975);
        return t * sd(x) / Math.sqrt(n);
    }

    public static double[] column(double[][] v, int k) {
        double[] c = new double[v.length];
        for (int i = 0; i < v.length; i++) c[i] = v[i][k];
        return c;
    }
}
