package app;

import model.*;
import petri.Simulator;

import org.apache.commons.math3.distribution.ChiSquaredDistribution;
import org.apache.commons.math3.distribution.FDistribution;
import org.apache.commons.math3.distribution.TDistribution;
import org.apache.commons.math3.stat.regression.OLSMultipleLinearRegression;

import java.util.Arrays;
import java.util.Random;
import java.util.function.Consumer;

/** Серії експериментів розділу 4: базовий експеримент, розподіл довжини черги, пошук порога, факторний план, ANOVA. */
public class Experiments {
    static final double WARM = 5_000, OBS = 200_000;
    static final int R = 40;

    /** Один прогін мережі Петрі з перехідним періодом; повертає результати. */
    static Results run(Params p, long seed) {
        DataLinkNet n = new DataLinkNet(p);
        Simulator s = new Simulator(n.net, seed);
        s.run(WARM);
        s.resetStatistics();
        s.run(WARM + OBS);
        return n.results(s);
    }

    static Params with(Consumer<Params> c) {
        Params p = new Params();
        c.accept(p);
        return p;
    }

    /** Серія з R незалежних прогонів: матриця [прогін][показник]. */
    static double[][] series(Params p, int runs, long seed0) {
        double[][] v = new double[runs][];
        for (int i = 0; i < runs; i++) v[i] = run(p, seed0 + i).vector();
        return v;
    }

    public static void main(String[] args) {
        String mode = args.length > 0 ? args[0] : "base";
        switch (mode) {
            case "base" -> base();
            case "dist" -> dist();
            case "threshold" -> threshold();
            case "factorial" -> factorial();
            case "anova" -> anova();
            case "offlevel" -> offLevel();
            case "proposals" -> proposals();
            default -> throw new IllegalArgumentException(mode);
        }
    }

    static void base() {
        Params p = new Params();
        System.out.println("== Базовий експеримент: " + R + " прогонів ==");
        double[][] v = new double[R][];
        double[] pk = new double[p.capB + 1];
        for (int i = 0; i < R; i++) {
            Results r = run(p, 100 + i);
            v[i] = r.vector();
            for (int k = 0; k <= p.capB; k++) pk[k] += r.distQueueB[k] / R;
        }
        for (int k = 0; k < Results.NAMES.length; k++) {
            double[] c = Stats.column(v, k);
            System.out.printf("%-12s %9.4f ± %.4f  (σ між прогонами %.4f)%n", Results.NAMES[k], Stats.mean(c), Stats.half95(c), Stats.sd(c));
        }
        double cum = 0;
        for (int k = 0; k <= p.capB; k++) {
            cum += pk[k];
            System.out.printf("p[%2d] = %.4f   F = %.4f%n", k, pk[k], cum);
        }
    }

    // ------------------------------------------------------------------ ідентифікація розподілу L_B
    static void dist() {
        Params p = new Params();
        int perRun = 50;
        int[] sample = new int[R * perRun];
        int m = 0;
        for (int i = 0; i < R; i++) {
            DataLinkNet n = new DataLinkNet(p);
            Simulator s = new Simulator(n.net, 100 + i);
            s.run(WARM);
            Random rt = new Random(500 + i);
            double[] t = new double[perRun];
            for (int j = 0; j < perRun; j++) t[j] = WARM + OBS * rt.nextDouble();
            Arrays.sort(t);
            for (double ti : t) {
                s.run(ti);
                sample[m++] = n.lenB.marking();
            }
        }
        int N = sample.length;
        int[] cnt = new int[p.capB + 1];
        for (int x : sample) cnt[x]++;
        double mean = 0, m2 = 0;
        for (int x : sample) { mean += x; m2 += (double) x * x; }
        mean /= N; m2 /= N;
        System.out.printf("== Вибірка L_B: N = %d (по %d моментів у %d прогонах); середнє %.3f, σ %.3f ==%n", N, perRun, R, mean, Math.sqrt(m2 - mean * mean));
        for (int k = 0; k <= 22; k++) System.out.printf("k=%2d  n=%4d  частота=%.4f%n", k, cnt[k], cnt[k] / (double) N);
        // H1: рівномірний розподіл на {0,...,19}; параметри a = 0, b = 19 задані (не оцінені)
        System.out.println("-- Гіпотеза 1: рівномірний розподіл на {0..20} (21 клас) --");
        chi2Uniform(cnt, 0, 20, 0);
        System.out.println("-- Гіпотеза 2: рівномірний розподіл на серединній частині {1..17} (за спостереженнями з цього проміжку) --");
        chi2Uniform(cnt, 1, 17, 0);
        // відстань Колмогорова між емпіричною функцією розподілу та рівномірною на {0..19}
        double cum = 0, d = 0;
        for (int k = 0; k <= 20; k++) {
            cum += cnt[k] / (double) N;
            double f = Math.min(1.0, (k + 1) / 20.0);
            d = Math.max(d, Math.abs(cum - f));
        }
        System.out.printf("D (Колмогоров, рівномірний на {0..19}) = %.4f%n", d);
    }

    static void chi2Uniform(int[] cnt, int a, int b, int est) {
        int N = 0;
        for (int k = a; k <= b; k++) N += cnt[k];
        int classes = b - a + 1;
        double e = N / (double) classes, chi = 0;
        for (int k = a; k <= b; k++) chi += (cnt[k] - e) * (cnt[k] - e) / e;
        int df = classes - 1 - est;
        double crit = new ChiSquaredDistribution(df).inverseCumulativeProbability(0.95);
        double pv = 1 - new ChiSquaredDistribution(df).cumulativeProbability(chi);
        System.out.printf("N = %d, класів %d, очікувана кількість %.1f, χ² = %.2f, df = %d, χ²кр(0,05) = %.2f, p = %.4f -> %s%n",
            N, classes, e, chi, df, crit, pv, chi < crit ? "не відхиляється" : "відхиляється");
    }

    // ------------------------------------------------------------------ пошук граничного значення
    static void threshold() {
        System.out.println("== Вплив порога H (N_B = 25), 40 прогонів ==");
        System.out.println("H | P_рез | M(L_B) | σ(L_B) | L_B,max | W_B, мс | P_пер | λ_рез, 1/с");
        for (int h : new int[] {1, 2, 5, 10, 15, 18, 20, 22, 23, 24, 25}) {
            Params p = with(q -> q.threshold = h);
            double[][] v = series(p, R, 100);
            System.out.printf("%2d | %.4f | %.3f | %.3f | %2.0f | %.1f | %.5f ± %.5f | %.3f%n", h,
                Stats.mean(Stats.column(v, 0)), Stats.mean(Stats.column(v, 1)), Stats.mean(Stats.column(v, 2)),
                Stats.mean(Stats.column(v, 3)), Stats.mean(Stats.column(v, 4)),
                Stats.mean(Stats.column(v, 5)), Stats.half95(Stats.column(v, 5)), Stats.mean(Stats.column(v, 11)));
        }
        System.out.println("== Довгі прогони (по 5·10^7 мс після перехідного періоду): L_B,max і P_пер ==");
        for (int h : new int[] {20, 23, 24, 25}) {
            Params p = with(q -> q.threshold = h);
            DataLinkNet n = new DataLinkNet(p);
            Simulator s = new Simulator(n.net, 4242 + h);
            s.run(WARM);
            s.resetStatistics();
            s.run(WARM + 5e7);
            Results r = n.results(s);
            System.out.printf("H = %2d: L_B,max = %d, P_пер = %.6f, втрачено в B: %d, прийнято в B: %d%n", h, r.maxQueueB, r.pOverflowB,
                n.dropB1.fired() + n.dropB2.fired(), n.toB1.fired() + n.toB2.fired());
        }
        System.out.println("== Вплив місткості N_B при H = 20, 40 прогонів ==");
        for (int nb : new int[] {19, 20, 21, 22, 25}) {
            Params p = with(q -> q.capB = nb);
            double[][] v = series(p, R, 100);
            System.out.printf("N_B = %2d: L_B,max = %.0f, P_пер = %.5f ± %.5f, M(L_B) = %.3f%n", nb,
                Stats.mean(Stats.column(v, 3)), Stats.mean(Stats.column(v, 5)), Stats.half95(Stats.column(v, 5)), Stats.mean(Stats.column(v, 1)));
        }
    }

    // ------------------------------------------------------------------ рівень відключення резерву
    static void offLevel() {
        System.out.println("== Вплив рівня відключення L_вимк (H = 20), 40 прогонів ==");
        System.out.println("L_вимк | P_рез | M(L_B) | σ(L_B) | L_B,max | W_B, мс | λ_рез, 1/с");
        for (int lv : new int[] {0, 2, 5, 8, 10, 12, 15, 18, 19}) {
            Params p = with(q -> q.offLevel = lv);
            double[][] v = series(p, R, 100);
            System.out.printf("%2d | %.4f ± %.4f | %.3f | %.3f | %2.0f | %.1f | %.2f%n", lv,
                Stats.mean(Stats.column(v, 0)), Stats.half95(Stats.column(v, 0)), Stats.mean(Stats.column(v, 1)), Stats.mean(Stats.column(v, 2)),
                Stats.mean(Stats.column(v, 3)), Stats.mean(Stats.column(v, 4)), Stats.mean(Stats.column(v, 11)));
        }
    }

    // ------------------------------------------------------------------ факторний експеримент 3^3 і регресія
    static final String[] FN = {"H", "τ_A", "t_рез"};
    static final double[][] RANGE = {{10, 24}, {9, 12}, {10, 18}};

    static void factorial() {
        int[] lv = {-1, 0, 1};
        int pts = 27;
        double[][] x = new double[pts * R][];
        double[][] y = new double[3][pts * R];   // відгуки: P_рез, M(L_B), M(W_B)
        int m = 0;
        for (int a : lv) for (int b : lv) for (int c : lv) {
            double[] xn = {a, b, c};
            double h = Math.round(mid(0) + xn[0] * half(0)), tau = mid(1) + xn[1] * half(1), tr = mid(2) + xn[2] * half(2);
            Params p = with(q -> { q.threshold = (int) h; q.arrMean = tau; q.bcReserve = tr; });
            for (int i = 0; i < R; i++) {
                Results r = run(p, 100 + i);
                x[m] = xn;
                y[0][m] = r.pReserve; y[1][m] = r.meanQueueB; y[2][m] = r.meanWaitB;
                m++;
            }
        }
        String[] resp = {"P_рез", "M(L_B)", "M(W_B), мс"};
        for (int j = 0; j < 3; j++) {
            System.out.println("== Відгук " + resp[j] + " ==");
            fit("лінійна модель b0 + Σ bi·xi", design(x, false), y[j]);
            fit("повна квадратична модель", design(x, true), y[j]);
        }
    }

    static double mid(int i) { return (RANGE[i][0] + RANGE[i][1]) / 2; }
    static double half(int i) { return (RANGE[i][1] - RANGE[i][0]) / 2; }

    /** Матриця плану: x1..x3 та, для квадратичної моделі, x_i·x_j (i ≤ j). */
    static double[][] design(double[][] x, boolean quad) {
        double[][] d = new double[x.length][];
        for (int r = 0; r < x.length; r++) {
            double[] row = quad ? new double[9] : new double[3];
            System.arraycopy(x[r], 0, row, 0, 3);
            if (quad) {
                int c = 3;
                for (int i = 0; i < 3; i++) for (int j = i; j < 3; j++) if (!(i == 0 && j == 0 && false)) { if (c < 9) row[c++] = x[r][i] * x[r][j]; }
            }
            d[r] = row;
        }
        return d;
    }

    static void fit(String name, double[][] xm, double[] y) {
        OLSMultipleLinearRegression ols = new OLSMultipleLinearRegression();
        ols.newSampleData(y, xm);
        double[] b = ols.estimateRegressionParameters();
        double[] se = ols.estimateRegressionParametersStandardErrors();
        int df = y.length - b.length;
        System.out.printf("-- %s: R² = %.4f, індекс кореляції R = %.4f, n = %d%n", name, ols.calculateRSquared(), Math.sqrt(ols.calculateRSquared()), y.length);
        for (int i = 0; i < b.length; i++) {
            double t = b[i] / se[i];
            double pv = 2 * (1 - new TDistribution(df).cumulativeProbability(Math.abs(t)));
            System.out.printf("   b%d = %10.4f  (se %.4f, p = %.4f)%n", i, b[i], se[i], pv);
        }
    }

    // ------------------------------------------------------------------ двофакторний ANOVA: правило відключення × H
    static void anova() {
        int[] hs = {10, 15, 20, 24};
        int A = 2, B = hs.length;
        double[][][] y = new double[3][A * B][];   // відгуки: P_рез, M(L_B), M(W_B)
        for (int a = 0; a < A; a++) for (int b = 0; b < B; b++) {
            int h = hs[b], rule = a;
            Params p = with(q -> { q.threshold = h; q.offLevel = rule == 0 ? 0 : h - 1; });
            double[][] v = series(p, R, 100);
            for (int j = 0; j < 3; j++) y[j][a * B + b] = Stats.column(v, new int[] {0, 1, 4}[j]);
        }
        String[] resp = {"P_рез", "M(L_B)", "M(W_B), мс"};
        for (int j = 0; j < 3; j++) {
            System.out.println("== Відгук " + resp[j] + " ==");
            for (int a = 0; a < A; a++) for (int b = 0; b < B; b++)
                System.out.printf("   правило %d, H = %2d: %.4f ± %.4f%n", a + 1, hs[b], Stats.mean(y[j][a * B + b]), Stats.half95(y[j][a * B + b]));
            twoWay(y[j], A, B);
        }
    }

    static void twoWay(double[][] cell, int A, int B) {
        int n = cell[0].length;
        double grand = 0;
        double[] ma = new double[A], mb = new double[B];
        double[][] mc = new double[A][B];
        for (int a = 0; a < A; a++) for (int b = 0; b < B; b++) {
            mc[a][b] = Stats.mean(cell[a * B + b]);
            grand += mc[a][b] / (A * B);
            ma[a] += mc[a][b] / B;
            mb[b] += mc[a][b] / A;
        }
        double ssA = 0, ssB = 0, ssAB = 0, ssE = 0;
        for (int a = 0; a < A; a++) ssA += B * n * (ma[a] - grand) * (ma[a] - grand);
        for (int b = 0; b < B; b++) ssB += A * n * (mb[b] - grand) * (mb[b] - grand);
        for (int a = 0; a < A; a++) for (int b = 0; b < B; b++) {
            ssAB += n * (mc[a][b] - ma[a] - mb[b] + grand) * (mc[a][b] - ma[a] - mb[b] + grand);
            for (double v : cell[a * B + b]) ssE += (v - mc[a][b]) * (v - mc[a][b]);
        }
        int dfA = A - 1, dfB = B - 1, dfAB = dfA * dfB, dfE = A * B * (n - 1);
        double msE = ssE / dfE, tot = ssA + ssB + ssAB + ssE;
        double[][] rows = {{ssA, dfA}, {ssB, dfB}, {ssAB, dfAB}, {ssE, dfE}};
        String[] nm = {"правило (A)", "поріг H (B)", "A × B", "залишок"};
        for (int i = 0; i < 4; i++) {
            double ms = rows[i][0] / rows[i][1];
            if (i < 3) {
                double f = ms / msE;
                double pv = 1 - new FDistribution(rows[i][1], dfE).cumulativeProbability(f);
                double fc = new FDistribution(rows[i][1], dfE).inverseCumulativeProbability(0.95);
                System.out.printf("   %-12s SS = %12.4f  df = %3.0f  MS = %12.5f  F = %10.2f  Fкр = %.2f  p = %.4g  частка %.3f%n", nm[i], rows[i][0], rows[i][1], ms, f, fc, pv, rows[i][0] / tot);
            } else System.out.printf("   %-12s SS = %12.4f  df = %3.0f  MS = %12.5f%n", nm[i], rows[i][0], rows[i][1], ms);
        }
    }

    // ------------------------------------------------------------------ пробні запуски пропозицій (розділ 5)
    static void proposals() {
        String[] names = {"0 базовий (H = 20, N_B = 25, t_рез = 15)", "1 H = 10", "2 H = 20, N_B = 22", "3 H = 10, N_B = 12",
            "4 t_рез = 12", "5 H = 10, N_B = 12, t_рез = 12",
            "6 базовий, навантаження +5 % (τ_A = 9,5)", "7 H = 10, N_B = 12, навантаження +5 %",
            "8 базовий, навантаження +10 % (τ_A = 9)", "9 H = 10, N_B = 12, навантаження +10 %"};
        Params[] ps = {
            with(q -> {}),
            with(q -> q.threshold = 10),
            with(q -> q.capB = 22),
            with(q -> { q.threshold = 10; q.capB = 12; }),
            with(q -> q.bcReserve = 12),
            with(q -> { q.threshold = 10; q.capB = 12; q.bcReserve = 12; }),
            with(q -> q.arrMean = 9.5),
            with(q -> { q.threshold = 10; q.capB = 12; q.arrMean = 9.5; }),
            with(q -> q.arrMean = 9),
            with(q -> { q.threshold = 10; q.capB = 12; q.arrMean = 9; })};
        System.out.println("сценарій | P_рез | M(L_B) | σ(L_B) | L_B,max | W_B, мс | P_пер | P_A | λ_рез, 1/с | X, 1/с   (середнє ± півширина 95 % ДІ, 40 прогонів)");
        for (int i = 0; i < ps.length; i++) {
            double[][] v = series(ps[i], R, 100);
            StringBuilder sb = new StringBuilder(names[i]);
            int[] idx = {0, 1, 2, 3, 4, 5, 6, 11, 12};
            for (int k : idx)
                sb.append(String.format(" | %.4f ± %.4f", Stats.mean(Stats.column(v, k)), Stats.half95(Stats.column(v, k))));
            System.out.println(sb);
        }
    }
}
