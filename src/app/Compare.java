package app;

import model.*;
import petri.Simulator;

/** Порівняння мережі Петрі з незалежною подійною моделлю: R прогонів, середнє та 95 % довірчий інтервал. */
public class Compare {
    static final double[] T_STUDENT_95 = {0, 12.706, 4.303, 3.182, 2.776, 2.571, 2.447, 2.365, 2.306, 2.262, 2.228};

    static double t95(int df) {
        if (df <= 10) return T_STUDENT_95[df];
        if (df <= 20) return 2.086;
        if (df <= 30) return 2.045;
        return 1.96;
    }

    public static void main(String[] args) {
        Params p = new Params();
        int runs = args.length > 0 ? Integer.parseInt(args[0]) : 30;
        double warm = args.length > 1 ? Double.parseDouble(args[1]) : 5_000;
        double len = args.length > 2 ? Double.parseDouble(args[2]) : 200_000;
        if (args.length > 3) p.offLevel = p.threshold - 1;   // альтернативне правило відключення
        double[][] a = new double[runs][], b = new double[runs][];
        for (int i = 0; i < runs; i++) {
            DataLinkNet n = new DataLinkNet(p);
            Simulator s = new Simulator(n.net, 1000 + i);
            s.run(warm); s.resetStatistics(); s.run(warm + len);
            a[i] = n.results(s).vector();
            DataLinkDES d = new DataLinkDES(p, 5000 + i);
            d.run(warm); d.resetStatistics(); d.run(warm + len);
            b[i] = d.results().vector();
        }
        System.out.printf("Прогонів: %d, перехідний період %.0f мс, час спостереження %.0f мс%n", runs, warm, len);
        System.out.printf("%-14s %24s %24s %s%n", "Характеристика", "Мережа Петрі", "Подійна модель", "ДІ перетинаються");
        for (int k = 0; k < Results.NAMES.length; k++) {
            double[] x = stat(a, k), y = stat(b, k);
            boolean ok = Math.abs(x[0] - y[0]) <= x[1] + y[1];
            System.out.printf("%-14s %12.5f ± %-9.5f %12.5f ± %-9.5f %s%n", Results.NAMES[k], x[0], x[1], y[0], y[1], ok ? "так" : "НІ");
        }
    }

    static double[] stat(double[][] v, int k) {
        int n = v.length;
        double m = 0;
        for (double[] r : v) m += r[k];
        m /= n;
        double s = 0;
        for (double[] r : v) s += (r[k] - m) * (r[k] - m);
        double sd = n > 1 ? Math.sqrt(s / (n - 1)) : 0;
        return new double[] {m, t95(n - 1) * sd / Math.sqrt(n)};
    }
}
