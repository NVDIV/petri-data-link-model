package app;

import model.*;
import petri.Simulator;

/**
 * Дослідження умов одного експерименту (розділ 4): тривалість перехідного періоду за формулою (3.1)
 * та необхідна кількість прогонів за формулою (3.5).
 */
public class Transient {
    public static void main(String[] args) {
        Params p = new Params();
        // ---- 1. Перехідний період: 5 прогонів, середнє на [0; t] (формула 3.2, час просувається нерівними кроками)
        double[] cp = {1000, 2000, 5000, 10_000, 20_000, 50_000, 100_000, 200_000, 400_000};
        int R = 5;
        double[][] yL = new double[R][cp.length], yP = new double[R][cp.length];
        for (int r = 0; r < R; r++) {
            DataLinkNet n = new DataLinkNet(p);
            Simulator s = new Simulator(n.net, 2000 + r);
            for (int c = 0; c < cp.length; c++) {
                s.run(cp[c]);
                yL[r][c] = n.lenB.mean(s.observed());
                yP[r][c] = n.resOn.mean(s.observed());
            }
        }
        System.out.println("== Середнє на [0; t] у 5 прогонах (початок з порожньої системи) ==");
        System.out.println("t, мс | L_B середня за прогонами | розмах | P_рез за прогонами | розмах");
        for (int c = 0; c < cp.length; c++) {
            StringBuilder sb = new StringBuilder(String.format("%8.0f |", cp[c]));
            double mn = 1e9, mx = -1e9;
            for (int r = 0; r < R; r++) { sb.append(String.format(" %6.3f", yL[r][c])); mn = Math.min(mn, yL[r][c]); mx = Math.max(mx, yL[r][c]); }
            sb.append(String.format(" | %6.3f |", mx - mn));
            mn = 1e9; mx = -1e9;
            for (int r = 0; r < R; r++) { sb.append(String.format(" %6.4f", yP[r][c])); mn = Math.min(mn, yP[r][c]); mx = Math.max(mx, yP[r][c]); }
            sb.append(String.format(" | %6.4f", mx - mn));
            System.out.println(sb);
        }
        // ---- 2. Динаміка ансамблю: середнє за 1000 прогонів у вікнах по 500 мс
        int E = 1000, W = 20;
        double[] aL = new double[W], aP = new double[W];
        for (int r = 0; r < E; r++) {
            DataLinkNet n = new DataLinkNet(p);
            Simulator s = new Simulator(n.net, 7000 + r);
            for (int w = 0; w < W; w++) {
                s.run((w + 1) * 500.0);
                aL[w] += n.lenB.mean(s.observed()) / E;
                aP[w] += n.resOn.mean(s.observed()) / E;
                s.resetStatistics();
            }
        }
        System.out.println("== Ансамбль 1000 прогонів: середнє у вікнах по 500 мс ==");
        for (int w = 0; w < W; w++) System.out.printf("вікно %2d (%5.1f-%5.1f с): L_B = %6.3f  P_рез = %6.4f%n", w + 1, w * 0.5, (w + 1) * 0.5, aL[w], aP[w]);
        // ---- 2б. Зсув оцінки залежно від тривалості відкинутого періоду W (спостереження 30 000 мс)
        double[] warms = {0, 500, 1000, 2000, 3000, 5000, 10_000};
        System.out.println("== Зсув оцінки: середнє за 1000 прогонами на [W; W + 30 000] ==");
        for (double w0 : warms) {
            double[] yl = new double[E], yp = new double[E];
            for (int r = 0; r < E; r++) {
                DataLinkNet n = new DataLinkNet(p);
                Simulator s = new Simulator(n.net, 11000 + r);
                s.run(w0);
                s.resetStatistics();
                s.run(w0 + 30_000);
                yl[r] = n.lenB.mean(s.observed());
                yp[r] = n.resOn.mean(s.observed());
            }
            System.out.printf("W = %6.0f мс: L_B = %.4f ± %.4f, P_рез = %.4f ± %.4f%n", w0, Stats.mean(yl), Stats.half95(yl), Stats.mean(yp), Stats.half95(yp));
        }
        // ---- 3. Кількість прогонів за (3.5): n = 20 (σ / ε)^2
        int N = 60;
        double[][] v = new double[N][];
        for (int r = 0; r < N; r++) {
            DataLinkNet n = new DataLinkNet(p);
            Simulator s = new Simulator(n.net, 3000 + r);
            s.run(5000);
            s.resetStatistics();
            s.run(205_000);
            v[r] = n.results(s).vector();
        }
        System.out.println("== Пілотна серія: 60 прогонів, спостереження 200 000 мс ==");
        System.out.println("показник | середнє | σ між прогонами | півширина ДІ (n=60)");
        for (int k = 0; k < Results.NAMES.length; k++) {
            double[] c = Stats.column(v, k);
            System.out.printf("%-12s | %9.4f | %8.4f | %8.4f%n", Results.NAMES[k], Stats.mean(c), Stats.sd(c), Stats.half95(c));
        }
        double[][] eps = {{0, 0.002}, {1, 0.02}, {4, 0.2}};
        System.out.println("== Необхідна кількість прогонів за формулою (3.5): n = 20 (σ / ε)^2 ==");
        for (double[] e : eps) {
            int k = (int) e[0];
            double sg = Stats.sd(Stats.column(v, k));
            System.out.printf("%-12s: σ = %.4f, ε = %.4f, n = %.1f%n", Results.NAMES[k], sg, e[1], 20 * (sg / e[1]) * (sg / e[1]));
        }
    }
}
