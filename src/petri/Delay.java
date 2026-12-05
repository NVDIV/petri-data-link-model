package petri;

import java.util.Random;

/** Часова затримка переходу: детермінована або випадкова величина з заданим законом розподілу. */
public interface Delay {
    double next(Random rnd);

    /** Детермінована затримка d. */
    static Delay constant(double d) {
        return rnd -> d;
    }

    /** Рівномірний розподіл на проміжку (d - s; d + s), тобто d ± s. */
    static Delay unif(double d, double s) {
        return rnd -> d - s + 2 * s * rnd.nextDouble();
    }

    /** Експоненціальний розподіл із середнім значенням d. */
    static Delay exp(double d) {
        return rnd -> -d * Math.log(1 - rnd.nextDouble());
    }
}
