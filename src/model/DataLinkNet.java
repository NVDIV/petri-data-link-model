package model;

import petri.*;

/**
 * Стохастична мережа Петрі системи передачі даних A -> B -> C з резервною апаратурою.
 * Позиції та переходи названо так само, як у розділі 2 пояснювальної записки.
 */
public final class DataLinkNet {
    public final PetriNet net = new PetriNet();
    public final Params p;
    // позиції: надходження та пункт A
    public final Place gen, inp, qA;
    // лінії AB
    public final Place ab1Free, ab2Free;
    // пункт B
    public final Place arrB1, arrB2, freeB, lenB, b1, b2;
    // лінії BC
    public final Place bc1Free, bc2Free, bc1Norm, bc1Res, bc2Norm, bc2Res;
    // резерв і лічильники
    public final Place resOn, resOff, lostA, lostB, done;
    // переходи
    public final Transition arrive, toA, dropA, send1, send2, toB1, toB2, dropB1, dropB2;
    public final Transition go1n, go1r, go2n, go2r, tx1n, tx1r, tx2n, tx2r, connect, disconnect;

    public DataLinkNet(Params p) {
        this.p = p;
        // --- позиції та початкове маркірування
        gen = net.place("Gen", 1);
        inp = net.place("Inp", 0);
        qA = net.place("QA", 0);
        ab1Free = net.place("AB1free", 1);
        ab2Free = net.place("AB2free", 1);
        arrB1 = net.place("ArrB1", 0);
        arrB2 = net.place("ArrB2", 0);
        freeB = net.place("FreeB", p.capB);
        lenB = net.place("LenB", 0);
        b1 = net.place("B1", 0);
        b2 = net.place("B2", 0);
        bc1Free = net.place("BC1free", 1);
        bc2Free = net.place("BC2free", 1);
        bc1Norm = net.place("BC1norm", 0);
        bc1Res = net.place("BC1res", 0);
        bc2Norm = net.place("BC2norm", 0);
        bc2Res = net.place("BC2res", 0);
        resOn = net.place("ResOn", 0);
        resOff = net.place("ResOff", 1);
        lostA = net.place("LostA", 0);
        lostB = net.place("LostB", 0);
        done = net.place("Done", 0);

        // --- надходження пакетів і накопичувач A: при заповненому накопичувачі (QA >= capA) пакет втрачається
        arrive = net.transition("Arrive", Delay.unif(p.arrMean, p.arrHalf), 0);
        net.in(gen, arrive, 1); net.out(arrive, gen, 1); net.out(arrive, inp, 1);
        toA = net.transition("ToA", Delay.constant(0), 0);
        net.in(inp, toA, 1); net.out(toA, qA, 1);
        dropA = net.transition("DropA", Delay.constant(0), 1);
        net.in(inp, dropA, 1); net.out(dropA, lostA, 1);
        net.test(qA, dropA, p.capA);

        // --- передача лініями AB (AB1 має вищий пріоритет, коли вільні обидві лінії)
        send1 = net.transition("Send1", Delay.constant(p.ab1), 1);
        net.in(qA, send1, 1); net.in(ab1Free, send1, 1); net.out(send1, ab1Free, 1); net.out(send1, arrB1, 1);
        send2 = net.transition("Send2", Delay.unif(p.ab2Mean, p.ab2Half), 0);
        net.in(qA, send2, 1); net.in(ab2Free, send2, 1); net.out(send2, ab2Free, 1); net.out(send2, arrB2, 1);

        // --- надходження в накопичувач B (або втрата при переповненні)
        toB1 = net.transition("ToB1", Delay.constant(0), 1);
        net.in(arrB1, toB1, 1); net.in(freeB, toB1, 1); net.out(toB1, b1, 1); net.out(toB1, lenB, 1);
        dropB1 = net.transition("DropB1", Delay.constant(0), 0);
        net.in(arrB1, dropB1, 1); net.out(dropB1, lostB, 1);
        toB2 = net.transition("ToB2", Delay.constant(0), 1);
        net.in(arrB2, toB2, 1); net.in(freeB, toB2, 1); net.out(toB2, b2, 1); net.out(toB2, lenB, 1);
        dropB2 = net.transition("DropB2", Delay.constant(0), 0);
        net.in(arrB2, dropB2, 1); net.out(dropB2, lostB, 1);

        // --- початок передачі лініями BC: звичайний режим (ResOff) або з резервом (ResOn)
        go1n = go(1, "Go1n", b1, bc1Free, bc1Norm, resOff);
        go1r = go(1, "Go1r", b1, bc1Free, bc1Res, resOn);
        go2n = go(2, "Go2n", b2, bc2Free, bc2Norm, resOff);
        go2r = go(2, "Go2r", b2, bc2Free, bc2Res, resOn);
        tx1n = tx("Tx1n", Delay.unif(p.bc1Mean, p.bc1Half), bc1Norm, bc1Free);
        tx1r = tx("Tx1r", Delay.constant(p.bcReserve), bc1Res, bc1Free);
        tx2n = tx("Tx2n", Delay.constant(p.bc2), bc2Norm, bc2Free);
        tx2r = tx("Tx2r", Delay.constant(p.bcReserve), bc2Res, bc2Free);

        // --- керування резервом: підключення при LenB >= H, відключення при LenB <= offLevel
        connect = net.transition("Connect", Delay.constant(0), 3);
        net.in(resOff, connect, 1); net.out(connect, resOn, 1);
        net.test(lenB, connect, p.threshold);
        disconnect = net.transition("Disconnect", Delay.constant(0), 3);
        net.in(resOn, disconnect, 1); net.out(disconnect, resOff, 1);
        net.test(freeB, disconnect, p.capB - p.offLevel);
    }

    private Transition go(int line, String name, Place queue, Place lineFree, Place busy, Place mode) {
        Transition t = net.transition(name, Delay.constant(0), 0);
        net.in(queue, t, 1); net.in(lenB, t, 1); net.in(lineFree, t, 1);
        net.out(t, busy, 1); net.out(t, freeB, 1);
        net.test(mode, t, 1);
        return t;
    }

    private Transition tx(String name, Delay d, Place busy, Place lineFree) {
        Transition t = net.transition(name, d, 0);
        net.in(busy, t, 1); net.out(t, lineFree, 1); net.out(t, done, 1);
        return t;
    }

    /** Вихідні змінні за результатами імітації (статистика збирається Simulator-ом). */
    public Results results(Simulator sim) {
        double T = sim.observed();
        Results r = new Results();
        r.pReserve = resOn.mean(T);
        r.distQueueB = new double[p.capB + 1];
        for (int k = 0; k <= p.capB; k++) r.distQueueB[k] = lenB.fraction(k, T);
        double[] mom = Results.momentsOf(r.distQueueB);
        r.meanQueueB = lenB.mean(T);
        r.sdQueueB = mom[1];
        r.minQueueB = lenB.min();
        r.maxQueueB = lenB.max();
        long enteredB = toB1.fired() + toB2.fired();
        long lostBn = dropB1.fired() + dropB2.fired();
        r.meanWaitB = enteredB == 0 ? 0 : r.meanQueueB / (enteredB / T);     // закон Літтла
        r.pOverflowB = enteredB + lostBn == 0 ? 0 : (double) lostBn / (enteredB + lostBn);
        long arrivals = toA.fired() + dropA.fired();
        r.pLossA = arrivals == 0 ? 0 : (double) dropA.fired() / arrivals;
        r.rhoAB1 = send1.busyFraction(T);
        r.rhoAB2 = send2.busyFraction(T);
        r.rhoBC1 = tx1n.busyFraction(T) + tx1r.busyFraction(T);
        r.rhoBC2 = tx2n.busyFraction(T) + tx2r.busyFraction(T);
        r.connectRate = connect.fired() / T * 1000;
        r.throughput = (tx1n.fired() + tx1r.fired() + tx2n.fired() + tx2r.fired()) / T * 1000;
        return r;
    }
}
