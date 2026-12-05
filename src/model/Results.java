package model;

/** Вихідні змінні одного прогону моделі. */
public class Results {
    public double pReserve;        // ймовірність підключення резерву (частка часу)
    public double meanQueueB;      // середня довжина черги в накопичувачі B
    public double sdQueueB;        // середнє квадратичне відхилення довжини черги
    public int minQueueB, maxQueueB;
    public double[] distQueueB;    // частки часу p_k, k = 0..capB
    public double meanWaitB;       // середній час очікування пакета в накопичувачі B, мс
    public double pOverflowB;      // частка пакетів, втрачених через переповнення B
    public double pLossA;          // частка пакетів, втрачених у пункті A
    public double rhoAB1, rhoAB2, rhoBC1, rhoBC2; // завантаження ліній
    public double connectRate;     // підключень резерву за секунду
    public double throughput;      // доставлених у пункт C пакетів за секунду

    /** Назви та значення скалярних характеристик для таблиць і порівнянь. */
    public static final String[] NAMES = {
        "P_рез", "L_B середня", "σ(L_B)", "L_B макс", "W_B, мс", "P_пер(B)", "P_A",
        "ρ_AB1", "ρ_AB2", "ρ_BC1", "ρ_BC2", "λ_рез, 1/с", "X, 1/с"};

    public double[] vector() {
        return new double[] {pReserve, meanQueueB, sdQueueB, maxQueueB, meanWaitB, pOverflowB, pLossA,
            rhoAB1, rhoAB2, rhoBC1, rhoBC2, connectRate, throughput};
    }

    /** Обчислення середнього та СКВ з гістограми часу перебування. */
    public static double[] momentsOf(double[] fractions) {
        double m = 0, m2 = 0;
        for (int k = 0; k < fractions.length; k++) {
            m += k * fractions[k];
            m2 += (double) k * k * fractions[k];
        }
        return new double[] {m, Math.sqrt(Math.max(0, m2 - m * m))};
    }
}
