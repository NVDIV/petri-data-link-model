package petri;

/** Позиція мережі Петрі: маркірування та статистика, що збирається на інтервалах між подіями. */
public class Place {
    public static final int MAX_MARK = 64;      // верхня межа маркірування для гістограми

    public final String name;
    int marking;                               // поточна кількість маркерів
    double area;                               // інтеграл маркірування за часом
    final double[] timeAt = new double[MAX_MARK + 1]; // час перебування з кожним значенням маркірування
    int min, max;                              // мінімальне та максимальне спостережене маркірування

    public Place(String name, int initial) {
        this.name = name;
        this.marking = initial;
        this.min = initial;
        this.max = initial;
    }

    public int marking() {
        return marking;
    }

    /** Збір статистики на інтервалі тривалістю dt, протягом якого маркірування не змінювалось. */
    void doStatistics(double dt) {
        if (dt <= 0) return;
        area += marking * dt;
        timeAt[Math.min(marking, MAX_MARK)] += dt;
        if (marking < min) min = marking;
        if (marking > max) max = marking;
    }

    void resetStatistics() {
        area = 0;
        java.util.Arrays.fill(timeAt, 0);
        min = marking;
        max = marking;
    }

    /** Середнє маркірування за спостережений час T. */
    public double mean(double observed) {
        return area / observed;
    }

    /** Частка часу, протягом якої маркірування дорівнювало k. */
    public double fraction(int k, double observed) {
        return timeAt[Math.min(k, MAX_MARK)] / observed;
    }

    public int min() {
        return min;
    }

    public int max() {
        return max;
    }
}
