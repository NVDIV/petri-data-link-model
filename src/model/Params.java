package model;

/** Вхідні змінні та параметри моделі системи передачі даних (час у мілісекундах). */
public class Params {
    public double arrMean = 10, arrHalf = 5;     // інтервал надходження пакетів у пункт A: unif(10; 5)
    public double ab1 = 20;                      // лінія AB1: детермінований час передачі
    public double ab2Mean = 20, ab2Half = 5;     // лінія AB2: unif(20; 5)
    public double bc1Mean = 25, bc1Half = 3;     // лінія BC1: unif(25; 3)
    public double bc2 = 25;                      // лінія BC2: детермінований час передачі
    public double bcReserve = 15;                // час передачі лініями BC при підключеному резерві
    public int capA = 20;                        // місткість накопичувача A
    public int capB = 25;                        // місткість накопичувача B
    public int threshold = 20;                   // граничне значення черги в накопичувачі B
    public int offLevel = 0;                     // резерв відключається, коли довжина черги не перевищує offLevel

    public Params copy() {
        Params c = new Params();
        c.arrMean = arrMean; c.arrHalf = arrHalf; c.ab1 = ab1;
        c.ab2Mean = ab2Mean; c.ab2Half = ab2Half;
        c.bc1Mean = bc1Mean; c.bc1Half = bc1Half; c.bc2 = bc2;
        c.bcReserve = bcReserve; c.capA = capA; c.capB = capB;
        c.threshold = threshold; c.offLevel = offLevel;
        return c;
    }
}
