package petri;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Алгоритм імітації стохастичної мережі Петрі з просуванням часу до найближчої події:
 * доки поточний час менший за час моделювання, визначається найближчий момент виходу з переходу,
 * збирається статистика на інтервалі до нього, час просувається, виконується вихід з переходів та
 * запуск усіх переходів, для яких виконана умова (з розв'язанням конфліктів за пріоритетом і ймовірністю).
 */
public class Simulator {
    private final PetriNet net;
    private final Random rnd;
    private double time = 0;
    private double statsStart = 0;
    private PrintStream trace;
    private long traceLimit;
    private double traceFrom = 0;   // протокол ведеться лише з цього моменту часу
    private Runnable observer;      // перевірка стану після кожного моменту зміни стану (верифікація)
    private long instants;          // кількість оброблених моментів подій

    public Simulator(PetriNet net, long seed) {
        this.net = net;
        this.rnd = new Random(seed);
    }

    /** Увімкнути протокол подій: виводиться не більше limit записів. */
    public void setTrace(PrintStream out, long limit) {
        setTrace(out, limit, 0);
    }

    /** Протокол подій: не більше limit записів, починаючи з моменту from. */
    public void setTrace(PrintStream out, long limit, double from) {
        this.trace = out;
        this.traceLimit = limit;
        this.traceFrom = from;
    }

    /** Викликати observer після обробки кожного моменту, в який змінювався стан моделі. */
    public void setObserver(Runnable observer) {
        this.observer = observer;
    }

    public long instants() {
        return instants;
    }

    public double time() {
        return time;
    }

    /** Тривалість спостереження після останнього скидання статистики. */
    public double observed() {
        return time - statsStart;
    }

    /** Імітація до моменту endTime. Можна викликати повторно для продовження. */
    public void run(double endTime) {
        processInstant();
        while (true) {
            double next = nextExitTime();
            if (next >= endTime) {
                advance(endTime);
                break;
            }
            advance(next);
            processInstant();
        }
    }

    /** Скинути статистику (наприклад, після перехідного періоду). */
    public void resetStatistics() {
        for (Place p : net.places) p.resetStatistics();
        for (Transition t : net.transitions) {
            t.fired = 0;
            t.busyTime = 0;
        }
        statsStart = time;
    }

    private double nextExitTime() {
        double min = Double.POSITIVE_INFINITY;
        for (Transition t : net.transitions) if (t.exitTime < min) min = t.exitTime;
        return min;
    }

    /** Просування часу з урахуванням статистики: вона збирається ДО зміни стану. */
    private void advance(double t) {
        double dt = t - time;
        for (Place p : net.places) p.doStatistics(dt);
        if (dt > 0) for (Transition tr : net.transitions) if (!tr.idle()) tr.busyTime += dt;
        time = t;
    }

    /** Зміна стану моделі в поточний момент: виходи з переходів і запуски, доки є що виконувати. */
    private void processInstant() {
        instants++;
        boolean progress;
        do {
            progress = false;
            for (Transition t : net.transitions) {
                if (t.exitTime <= time) {
                    t.outAct();
                    log("вихід  ", t);
                    progress = true;
                }
            }
            Transition chosen = chooseEnabled();
            if (chosen != null) {
                chosen.inAct(time, rnd);
                log("запуск ", chosen);
                progress = true;
            }
        } while (progress);
        if (observer != null) observer.run();
    }

    /** Розв'язання конфлікту: серед переходів з найвищим пріоритетом вибір за ймовірностями запуску. */
    private Transition chooseEnabled() {
        List<Transition> best = new ArrayList<>();
        int bestPriority = Integer.MIN_VALUE;
        for (Transition t : net.transitions) {
            if (!t.enabled()) continue;
            if (t.priority > bestPriority) {
                bestPriority = t.priority;
                best.clear();
            }
            if (t.priority == bestPriority) best.add(t);
        }
        if (best.isEmpty()) return null;
        if (best.size() == 1) return best.get(0);
        double sum = 0;
        for (Transition t : best) sum += t.probability;
        double r = rnd.nextDouble() * sum;
        for (Transition t : best) {
            r -= t.probability;
            if (r <= 0) return t;
        }
        return best.get(best.size() - 1);
    }

    private void log(String what, Transition t) {
        if (trace == null || traceLimit <= 0 || time < traceFrom) return;
        traceLimit--;
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("t = %10.3f  %s %-10s маркірування:", time, what, t.name));
        for (Place p : net.places)
            if (p.marking > 0 && !p.name.startsWith("Lost") && !p.name.equals("Done")) sb.append(' ').append(p.name).append('=').append(p.marking);
        trace.println(sb);
    }
}
