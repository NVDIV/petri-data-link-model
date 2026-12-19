package app;

import model.*;
import petri.Simulator;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Верифікація алгоритму імітації варіюванням вхідних змінних: для кожного набору значень порівнюємо,
 * як змінились вихідні змінні відносно базового прогону, з тим, що очікується з логіки роботи системи.
 * Також записує фрагмент протоколу подій.
 */
public class Verify {
    static final double WARM = 5_000, LEN = 200_000;
    static final int RUNS = 10;

    // індекси у Results.vector()
    static final int P_RES = 0, L_MEAN = 1, L_MAX = 3, W = 4, P_OVF = 5, P_A = 6, X = 12;

    /** Рядок таблиці: що змінено, очікувана реакція моделі та її перевірка (v — результат, b — базовий). */
    record Row(String change, Consumer<Params> set, String expected, Check check) {}

    interface Check { boolean ok(double[] v, double[] b); }

    public static void main(String[] args) {
        table();
        protocol();
    }

    /** Середні за RUNS прогонами значення характеристик; для L_B макс — максимум за прогонами. */
    static double[] run(Params p) {
        double[][] v = new double[RUNS][];
        for (int i = 0; i < RUNS; i++) {
            DataLinkNet n = new DataLinkNet(p);
            Simulator s = new Simulator(n.net, 1000 + i);
            s.run(WARM);
            s.resetStatistics();
            s.run(WARM + LEN);
            v[i] = n.results(s).vector();
        }
        double[] r = new double[v[0].length];
        for (int k = 0; k < r.length; k++) {
            double[] c = Stats.column(v, k);
            r[k] = k == L_MAX ? max(c) : Stats.mean(c);
        }
        return r;
    }

    static double max(double[] x) {
        double m = x[0];
        for (double a : x) m = Math.max(m, a);
        return m;
    }

    static void table() {
        List<Row> rows = new ArrayList<>();
        rows.add(new Row("1  базові значення", p -> {}, "—", (v, b) -> true));
        rows.add(new Row("2  τ_A = 100 мс (детерміноване)", p -> { p.arrMean = 100; p.arrHalf = 0; },
            "P_рез = 0, L_B = 0, P_A = 0, X = 10 1/с",
            (v, b) -> v[P_RES] == 0 && v[L_MEAN] == 0 && v[P_A] == 0 && Math.abs(v[X] - 10) < 0.01));
        rows.add(new Row("3  τ_A = unif(12; 6) мс", p -> { p.arrMean = 12; p.arrHalf = 6; },
            "P_рез ↓, P_A ↓, X ↓ (≈ 83 1/с)",
            (v, b) -> v[P_RES] < b[P_RES] && v[P_A] <= b[P_A] && v[X] < b[X]));
        rows.add(new Row("4  τ_A = unif(8; 4) мс", p -> { p.arrMean = 8; p.arrHalf = 4; },
            "P_A ↑ (лінії AB не встигають), X ≈ 100 1/с",
            (v, b) -> v[P_A] > b[P_A] && Math.abs(v[X] - 100) < 2));
        rows.add(new Row("5  t_AB1 = t_AB2 = 25 мс", p -> { p.ab1 = 25; p.ab2Mean = 25; },
            "P_A ↑, X ↓ (≈ 80 1/с)",
            (v, b) -> v[P_A] > b[P_A] && v[X] < b[X]));
        rows.add(new Row("6  t_BC1 = unif(30; 3), t_BC2 = 30 мс", p -> { p.bc1Mean = 30; p.bc2 = 30; },
            "P_рез ↑",
            (v, b) -> v[P_RES] > b[P_RES]));
        rows.add(new Row("7  t_BC1 = t_BC2 = 15 мс", p -> { p.bc1Mean = 15; p.bc1Half = 0; p.bc2 = 15; },
            "P_рез ↓ (майже 0), L_B ↓",
            (v, b) -> v[P_RES] < b[P_RES] && v[L_MEAN] < b[L_MEAN]));
        rows.add(new Row("8  t_рез = 20 мс", p -> p.bcReserve = 20,
            "P_рез ↑", (v, b) -> v[P_RES] > b[P_RES]));
        rows.add(new Row("9  t_рез = 10 мс", p -> p.bcReserve = 10,
            "P_рез ↓", (v, b) -> v[P_RES] < b[P_RES]));
        rows.add(new Row("10 H = 10", p -> p.threshold = 10,
            "L_B ↓, W_B ↓, L_B макс ≤ H + 1 = 11",
            (v, b) -> v[L_MEAN] < b[L_MEAN] && v[W] < b[W] && v[L_MAX] <= 11));
        rows.add(new Row("11 H = 25 (= N_B)", p -> p.threshold = 25,
            "з'являється переповнення B: P_пер > 0",
            (v, b) -> v[P_OVF] > 0));
        rows.add(new Row("12 N_B = 20 (= H)", p -> p.capB = 20,
            "з'являється переповнення B: P_пер > 0",
            (v, b) -> v[P_OVF] > 0));
        rows.add(new Row("13 N_A = 5", p -> p.capA = 5,
            "P_A ↑", (v, b) -> v[P_A] > b[P_A]));
        rows.add(new Row("14 відключення резерву при L_B < H", p -> p.offLevel = p.threshold - 1,
            "P_рез ↓, L_B ↑ (тримається біля H)",
            (v, b) -> v[P_RES] < b[P_RES] && v[L_MEAN] > b[L_MEAN]));

        System.out.printf("Верифікація варіюванням вхідних змінних: %d прогонів на рядок, перехідний період %.0f мс,"
            + " час спостереження %.0f мс; незмінні змінні — базові (табл. 1.1)%n", RUNS, WARM, LEN);
        System.out.printf("%-38s | %7s | %7s | %6s | %8s | %8s | %7s | %7s | %-44s | %s%n",
            "Зміна вхідної змінної", "P_рез", "M(L_B)", "L_Bmax", "W_B, мс", "P_пер", "P_A", "X, 1/с", "Очікується", "Висновок");
        double[] base = null;
        for (Row r : rows) {
            Params p = new Params();
            r.set().accept(p);
            double[] v = run(p);
            if (base == null) base = v;
            System.out.printf("%-38s | %7.4f | %7.3f | %6.0f | %8.2f | %8.5f | %7.4f | %7.2f | %-44s | %s%n",
                r.change(), v[P_RES], v[L_MEAN], v[L_MAX], v[W], v[P_OVF], v[P_A], v[X], r.expected(),
                r == rows.get(0) ? "—" : r.check().ok(v, base) ? "відповідає" : "НЕ ВІДПОВІДАЄ");
        }
    }

    static void protocol() {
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
        System.out.println("Протокол подій: результати/протокол_подій.txt");
    }
}
