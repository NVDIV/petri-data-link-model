package model;

import java.util.ArrayDeque;
import java.util.PriorityQueue;
import java.util.Random;

/**
 * Незалежна (без мережі Петрі) подійна імітація тієї ж системи передачі даних.
 * Призначена для верифікації: результати мають збігатися з результатами мережі Петрі в межах довірчих інтервалів.
 */
public final class DataLinkDES {
    private static final int ARRIVAL = 0, AB_DONE = 1, BC_DONE = 2;

    private record Event(double time, long seq, int type, int line) implements Comparable<Event> {
        public int compareTo(Event o) {
            int c = Double.compare(time, o.time);
            return c != 0 ? c : Long.compare(seq, o.seq);
        }
    }

    private final Params p;
    private final Random rnd;
    private final PriorityQueue<Event> calendar = new PriorityQueue<>();
    private long seq = 0;
    private double now = 0, statsStart = 0;

    // стан моделі
    private int waitingA = 0;
    private final boolean[] abBusy = new boolean[2], bcBusy = new boolean[2];
    @SuppressWarnings("unchecked")
    private final ArrayDeque<Double>[] queueB = new ArrayDeque[] {new ArrayDeque<Double>(), new ArrayDeque<Double>()};
    private boolean reserve = false;

    // статистика
    private final double[] timeAtLen;
    private double backupTime, busyAB1, busyAB2, busyBC1, busyBC2;
    private int minLen, maxLen;
    private long arrived, lostA, enteredB, lostB, delivered, connections, startedBC;
    private double waitSum;

    public DataLinkDES(Params p, long seed) {
        this.p = p;
        this.rnd = new Random(seed);
        this.timeAtLen = new double[p.capB + 1];
        schedule(unif(p.arrMean, p.arrHalf), ARRIVAL, 0);
    }

    private double unif(double d, double s) {
        return d - s + 2 * s * rnd.nextDouble();
    }

    private void schedule(double t, int type, int line) {
        calendar.add(new Event(t, seq++, type, line));
    }

    private int lengthB() {
        return queueB[0].size() + queueB[1].size();
    }

    /** Імітація до моменту end (статистика збирається на кожному інтервалі до зміни стану). */
    public void run(double end) {
        while (!calendar.isEmpty() && calendar.peek().time() < end) {
            Event e = calendar.poll();
            doStatistics(e.time() - now);
            now = e.time();
            switch (e.type()) {
                case ARRIVAL -> onArrival();
                case AB_DONE -> onAbDone(e.line());
                default -> onBcDone(e.line());
            }
        }
        doStatistics(end - now);
        now = end;
    }

    private void doStatistics(double dt) {
        if (dt <= 0) return;
        int len = lengthB();
        timeAtLen[len] += dt;
        minLen = Math.min(minLen, len);
        maxLen = Math.max(maxLen, len);
        if (reserve) backupTime += dt;
        if (abBusy[0]) busyAB1 += dt;
        if (abBusy[1]) busyAB2 += dt;
        if (bcBusy[0]) busyBC1 += dt;
        if (bcBusy[1]) busyBC2 += dt;
    }

    public void resetStatistics() {
        java.util.Arrays.fill(timeAtLen, 0);
        backupTime = busyAB1 = busyAB2 = busyBC1 = busyBC2 = 0;
        minLen = maxLen = lengthB();
        arrived = lostA = enteredB = lostB = delivered = connections = startedBC = 0;
        waitSum = 0;
        statsStart = now;
    }

    // ---- події
    private void onArrival() {
        arrived++;
        if (waitingA < p.capA) waitingA++; else lostA++;
        startAB();
        schedule(now + unif(p.arrMean, p.arrHalf), ARRIVAL, 0);
    }

    private void startAB() {
        for (int i = 0; i < 2 && waitingA > 0; i++) {
            if (abBusy[i]) continue;
            waitingA--;
            abBusy[i] = true;
            double d = i == 0 ? p.ab1 : unif(p.ab2Mean, p.ab2Half);
            schedule(now + d, AB_DONE, i);
        }
    }

    private void onAbDone(int line) {
        abBusy[line] = false;
        if (lengthB() >= p.capB) {
            lostB++;
        } else {
            queueB[line].add(now);
            enteredB++;
        }
        updateReserve();
        startBC(line);
        startAB();
    }

    private void startBC(int line) {
        if (bcBusy[line] || queueB[line].isEmpty()) return;
        waitSum += now - queueB[line].poll();
        startedBC++;
        bcBusy[line] = true;
        double d = reserve ? p.bcReserve : (line == 0 ? unif(p.bc1Mean, p.bc1Half) : p.bc2);
        schedule(now + d, BC_DONE, line);
        updateReserve();
    }

    private void onBcDone(int line) {
        bcBusy[line] = false;
        delivered++;
        startBC(line);
    }

    /** Підключення при досягненні граничного значення, відключення при спорожненні (або при len <= offLevel). */
    private void updateReserve() {
        int len = lengthB();
        if (!reserve && len >= p.threshold) {
            reserve = true;
            connections++;
        } else if (reserve && len <= p.offLevel) {
            reserve = false;
        }
    }

    /** Інтенсивність потоку пакетів, прийнятих у накопичувач B, 1/мс (для перевірки закону Літтла). */
    public double acceptedRate() {
        return enteredB / (now - statsStart);
    }

    public Results results() {
        double T = now - statsStart;
        Results r = new Results();
        r.pReserve = backupTime / T;
        r.distQueueB = new double[p.capB + 1];
        for (int k = 0; k <= p.capB; k++) r.distQueueB[k] = timeAtLen[k] / T;
        double[] mom = Results.momentsOf(r.distQueueB);
        r.meanQueueB = mom[0];
        r.sdQueueB = mom[1];
        r.minQueueB = minLen;
        r.maxQueueB = maxLen;
        r.meanWaitB = startedBC == 0 ? 0 : waitSum / startedBC;                    // безпосереднє вимірювання
        r.pOverflowB = enteredB + lostB == 0 ? 0 : (double) lostB / (enteredB + lostB);
        r.pLossA = arrived == 0 ? 0 : (double) lostA / arrived;
        r.rhoAB1 = busyAB1 / T;
        r.rhoAB2 = busyAB2 / T;
        r.rhoBC1 = busyBC1 / T;
        r.rhoBC2 = busyBC2 / T;
        r.connectRate = connections / T * 1000;
        r.throughput = delivered / T * 1000;
        return r;
    }
}
