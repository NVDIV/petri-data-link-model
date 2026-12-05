package app;

import model.*;
import petri.Place;
import petri.Simulator;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Верифікація імітаційної моделі: інваріанти мережі, баланс пакетів, аналітичні перевірки на спрощених
 * випадках, порівняння з незалежною подійною моделлю на сітці значень вхідних змінних, закон Літтла.
 */
public class Verify {
    static final double WARM = 5_000, LEN = 200_000;

    /** Один прогін мережі Петрі з перехідним періодом; повертає вектор характеристик. */
    static double[] runNet(Params p, long seed) {
        DataLinkNet n = new DataLinkNet(p);
        Simulator s = new Simulator(n.net, seed);
        s.run(WARM);
        s.resetStatistics();
        s.run(WARM + LEN);
        return n.results(s).vector();
    }

    static double[] runDes(Params p, long seed) {
        DataLinkDES d = new DataLinkDES(p, seed);
        d.run(WARM);
        d.resetStatistics();
        d.run(WARM + LEN);
        return d.results().vector();
    }

    static double[][] series(Params p, int runs, boolean net) {
        double[][] v = new double[runs][];
        for (int i = 0; i < runs; i++) v[i] = net ? runNet(p, 1000 + i) : runDes(p, 5000 + i);
        return v;
    }

    public static void main(String[] args) {
        invariantsAndBalance();
        analytic();
        grid();
        little();
        protocol();
    }

    // ------------------------------------------------------------------ інваріанти та баланс пакетів
    static void invariantsAndBalance() {
        System.out.println("== 1. Інваріанти мережі та баланс пакетів (кожен момент зміни стану) ==");
        Params p = new Params();
        for (int rule = 0; rule < 2; rule++) {
            if (rule == 1) p.offLevel = p.threshold - 1;
            DataLinkNet n = new DataLinkNet(p);
            Simulator s = new Simulator(n.net, 77);
            long[] bad = new long[4];
            s.setObserver(() -> {
                if (n.freeB.marking() + n.lenB.marking() != p.capB) bad[0]++;
                if (n.lenB.marking() != n.b1.marking() + n.b2.marking()) bad[1]++;
                if (n.resOff.marking() + n.resOn.marking() != 1) bad[2]++;
                long generated = n.arrive.fired() - (n.arrive.running() ? 1 : 0);
                long inLines = (n.send1.running() ? 1 : 0) + (n.send2.running() ? 1 : 0)
                    + (n.tx1n.running() ? 1 : 0) + (n.tx1r.running() ? 1 : 0)
                    + (n.tx2n.running() ? 1 : 0) + (n.tx2r.running() ? 1 : 0);
                long placed = n.lostA.marking() + n.inp.marking() + n.qA.marking() + n.arrB1.marking() + n.arrB2.marking()
                    + n.lenB.marking() + n.bc1Norm.marking() + n.bc1Res.marking() + n.bc2Norm.marking() + n.bc2Res.marking()
                    + n.lostB.marking() + n.done.marking() + inLines;
                if (generated != placed) bad[3]++;
            });
            s.run(1_000_000);
            System.out.printf("правило відключення: %s; моментів змін стану: %d; порушень (2.3): %d, (2.4): %d, (2.5): %d; порушень балансу пакетів: %d%n",
                rule == 0 ? "при спорожненні" : "L_B < H", s.instants(), bad[0], bad[1], bad[2], bad[3]);
            System.out.printf("   згенеровано пакетів %d, доставлено %d, втрачено в A %d, втрачено в B %d%n",
                n.arrive.fired() - 1, n.done.marking(), n.lostA.marking(), n.lostB.marking());
        }
    }

    // ------------------------------------------------------------------ аналітичні перевірки
    record Case(String name, Params p, String[] metric, int[] idx, double[] expected) {}

    static void analytic() {
        System.out.println("== 2. Аналітичні перевірки (10 прогонів, мережа Петрі; середнє ± 95 % ДІ) ==");
        List<Case> cases = new ArrayList<>();
        Params a = new Params(); a.arrMean = 100; a.arrHalf = 0;
        cases.add(new Case("А: інтервал 100 мс (детермінований)", a,
            new String[] {"P_рез", "L_B середня", "P_A", "ρ_AB1", "ρ_AB2", "ρ_BC1", "X, 1/с"},
            new int[] {0, 1, 6, 7, 8, 9, 12}, new double[] {0, 0, 0, 20.0 / 100, 0, 25.0 / 100, 10}));
        Params b = new Params(); b.arrMean = 40; b.arrHalf = 0;
        cases.add(new Case("Б: інтервал 40 мс (детермінований)", b,
            new String[] {"P_рез", "P_A", "ρ_AB1", "ρ_AB2", "ρ_BC1", "X, 1/с"},
            new int[] {0, 6, 7, 8, 9, 12}, new double[] {0, 0, 20.0 / 40, 0, 25.0 / 40, 25}));
        Params c = new Params(); c.arrMean = 5; c.arrHalf = 0;
        cases.add(new Case("В: інтервал 5 мс (перевантаження ліній AB)", c,
            new String[] {"P_A", "ρ_AB1", "ρ_AB2", "X, 1/с"},
            new int[] {6, 7, 8, 12}, new double[] {1 - 0.1 / 0.2, 1, 1, 100}));
        Params d = new Params(); d.arrMean = 15; d.arrHalf = 0; d.bc1Mean = 1; d.bc1Half = 0; d.bc2 = 1;
        cases.add(new Case("Г: інтервал 15 мс, лінії BC майже миттєві (1 мс)", d,
            new String[] {"P_рез", "L_B середня", "L_B макс", "P_A", "ρ_BC1+ρ_BC2", "X, 1/с"},
            new int[] {0, 1, 3, 6, -1, 12}, new double[] {0, 0, 0, 0, 1.0 / 15, 1000.0 / 15}));
        for (Case k : cases) {
            double[][] v = series(k.p, 10, true);
            System.out.println(k.name);
            for (int i = 0; i < k.idx.length; i++) {
                double[] st = k.idx[i] >= 0 ? Compare.stat(v, k.idx[i]) : sumStat(v, 9, 10);
                System.out.printf("   %-12s очікується %9.4f   отримано %9.4f ± %.4f%n", k.metric[i], k.expected[i], st[0], st[1]);
            }
        }
    }

    static double[] sumStat(double[][] v, int i, int j) {
        double[][] w = new double[v.length][1];
        for (int r = 0; r < v.length; r++) w[r][0] = v[r][i] + v[r][j];
        return Compare.stat(w, 0);
    }

    // ------------------------------------------------------------------ сітка вхідних змінних
    static void grid() {
        System.out.println("== 3. Порівняння мережі Петрі з подійною моделлю (10 прогонів кожної; ДІ 95 %) ==");
        record Sc(String name, Consumer<Params> set) {}
        List<Sc> sc = new ArrayList<>();
        sc.add(new Sc("1  базовий (H = 20)", p -> {}));
        sc.add(new Sc("2  τ_A = unif(8; 4)", p -> { p.arrMean = 8; p.arrHalf = 4; }));
        sc.add(new Sc("3  τ_A = unif(12; 6)", p -> { p.arrMean = 12; p.arrHalf = 6; }));
        sc.add(new Sc("4  H = 5", p -> p.threshold = 5));
        sc.add(new Sc("5  H = 10", p -> p.threshold = 10));
        sc.add(new Sc("6  H = 24", p -> p.threshold = 24));
        sc.add(new Sc("7  H = 25", p -> p.threshold = 25));
        sc.add(new Sc("8  відключення при L_B < H", p -> p.offLevel = p.threshold - 1));
        sc.add(new Sc("9  t_рез = 20 мс", p -> p.bcReserve = 20));
        sc.add(new Sc("10 t_рез = 10 мс", p -> p.bcReserve = 10));
        sc.add(new Sc("11 N_B = 20, H = 20", p -> p.capB = 20));
        sc.add(new Sc("12 N_A = 5", p -> p.capA = 5));
        sc.add(new Sc("13 t_AB1 = t_AB2 = 25 мс", p -> { p.ab1 = 25; p.ab2Mean = 25; }));
        System.out.printf("%-28s | %-17s | %-17s | %-17s | %-17s | %-17s | %s%n", "Сценарій", "P_рез", "L_B середня", "W_B, мс", "P_пер", "P_A", "усі 13 ДІ");
        for (Sc s : sc) {
            Params p = new Params();
            s.set().accept(p);
            double[][] x = series(p, 10, true), y = series(p, 10, false);
            StringBuilder sb = new StringBuilder(String.format("%-28s |", s.name()));
            int[] show = {0, 1, 4, 5, 6};
            for (int k : show) {
                double[] u = Compare.stat(x, k), w = Compare.stat(y, k);
                sb.append(String.format(" %7.4f / %-7.4f |", u[0], w[0]));
            }
            int bad = 0;
            for (int k = 0; k < Results.NAMES.length; k++) {
                double[] u = Compare.stat(x, k), w = Compare.stat(y, k);
                if (Math.abs(u[0] - w[0]) > u[1] + w[1]) { bad++; }
            }
            sb.append(bad == 0 ? " збігаються" : " розбіжностей: " + bad);
            System.out.println(sb);
        }
    }

    // ------------------------------------------------------------------ закон Літтла
    static void little() {
        System.out.println("== 4. Закон Літтла в подійній моделі: L/λ_B проти безпосередньо виміряного часу очікування ==");
        Params p = new Params();
        for (int i = 0; i < 3; i++) {
            DataLinkDES d = new DataLinkDES(p, 9000 + i);
            d.run(WARM);
            d.resetStatistics();
            d.run(WARM + LEN);
            Results r = d.results();
            System.out.printf("прогін %d: L̄_B = %.4f, λ_B = %.5f 1/мс, L̄_B/λ_B = %.3f мс, виміряно %.3f мс%n",
                i + 1, r.meanQueueB, d.acceptedRate(), r.meanQueueB / d.acceptedRate(), r.meanWaitB);
        }
    }

    // ------------------------------------------------------------------ протокол подій
    static void protocol() {
        System.out.println("== 5. Протокол подій (файл результати/протокол_подій.txt) ==");
        Params p = new Params();
        DataLinkNet n = new DataLinkNet(p);
        try (PrintStream out = new PrintStream("результати/протокол_подій.txt", "UTF-8")) {
            Simulator s = new Simulator(n.net, 1);
            s.setTrace(out, 400);
            s.run(600);
            out.println("-- кінець фрагмента: час моделювання 600 мс");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        System.out.println("записано");
    }
}
