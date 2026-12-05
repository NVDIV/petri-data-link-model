package petri;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Одноканальний перехід мережі Петрі з часовою затримкою, пріоритетом та ймовірністю запуску.
 * Одноканальність означає, що перехід не може розпочати новий запуск, доки не завершився попередній.
 */
public class Transition {
    public final String name;
    final Delay delay;
    final int priority;          // більше значення - вищий пріоритет
    final double probability;    // вага при розв'язанні конфлікту переходів з однаковим пріоритетом
    final List<Place> inPlaces = new ArrayList<>();
    final List<Integer> inMult = new ArrayList<>();
    final List<Place> outPlaces = new ArrayList<>();
    final List<Integer> outMult = new ArrayList<>();
    double exitTime = Double.POSITIVE_INFINITY; // момент виходу з переходу (календар подій)
    long fired;                                  // кількість запусків після останнього скидання статистики
    double busyTime;                             // час, протягом якого перехід виконується (є невиконаний вихід)

    public Transition(String name, Delay delay, int priority, double probability) {
        this.name = name;
        this.delay = delay;
        this.priority = priority;
        this.probability = probability;
    }

    public long fired() {
        return fired;
    }

    /** Частка спостереженого часу, протягом якого перехід виконується: завантаження пристрою, що він моделює. */
    public double busyFraction(double observed) {
        return busyTime / observed;
    }

    /** Перехід виконується (є запуск, вихід з якого ще не відбувся). */
    public boolean running() {
        return exitTime != Double.POSITIVE_INFINITY;
    }

    boolean idle() {
        return exitTime == Double.POSITIVE_INFINITY;
    }

    /** Умова запуску: перехід вільний, а в кожній вхідній позиції маркерів не менше кратності дуги. */
    boolean enabled() {
        if (!idle()) return false;
        for (int i = 0; i < inPlaces.size(); i++)
            if (inPlaces.get(i).marking < inMult.get(i)) return false;
        return true;
    }

    /** Вхід у перехід: забрати маркери з вхідних позицій і запланувати момент виходу. */
    void inAct(double time, Random rnd) {
        for (int i = 0; i < inPlaces.size(); i++) inPlaces.get(i).marking -= inMult.get(i);
        exitTime = time + delay.next(rnd);
        fired++;
    }

    /** Вихід з переходу: додати маркери до вихідних позицій і звільнити перехід. */
    void outAct() {
        for (int i = 0; i < outPlaces.size(); i++) outPlaces.get(i).marking += outMult.get(i);
        exitTime = Double.POSITIVE_INFINITY;
    }
}
