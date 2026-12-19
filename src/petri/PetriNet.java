package petri;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Стохастична мережа Петрі: позиції, переходи та дуги з кратностями. */
public class PetriNet {
    final List<Place> places = new ArrayList<>();
    final List<Transition> transitions = new ArrayList<>();
    private final List<TestArc> tests = new ArrayList<>(); // дуги-умови — для опису структури мережі

    /** Дуга-умова: перехід t перевіряє, що в позиції p є щонайменше k маркерів. */
    private record TestArc(Transition t, Place p, int k) {}

    public Place place(String name, int initialMarking) {
        Place p = new Place(name, initialMarking);
        places.add(p);
        return p;
    }

    public Transition transition(String name, Delay delay, int priority) {
        return transition(name, delay, priority, 1.0);
    }

    public Transition transition(String name, Delay delay, int priority, double probability) {
        Transition t = new Transition(name, delay, priority, probability);
        transitions.add(t);
        return t;
    }

    /** Вхідна дуга з позиції p у перехід t кратності k. */
    public void in(Place p, Transition t, int k) {
        t.inPlaces.add(p);
        t.inMult.add(k);
    }

    /** Вихідна дуга з переходу t у позицію p кратності k. */
    public void out(Transition t, Place p, int k) {
        t.outPlaces.add(p);
        t.outMult.add(k);
    }

    /**
     * Дуга-умова: перехід запускається, лише якщо в позиції не менше k маркерів, але маркери не змінюються
     * (вхідна та вихідна дуги однакової кратності, що спрацьовують в один момент часу).
     */
    public void test(Place p, Transition t, int k) {
        in(p, t, k);
        out(t, p, k);
        tests.add(new TestArc(t, p, k));
    }

    public List<Place> places() {
        return places;
    }

    public List<Transition> transitions() {
        return transitions;
    }

    /**
     * Структура мережі текстом: для кожного переходу — з яких позицій забирає маркери, у які додає,
     * які лише перевіряє (дуга-умова); для кожної позиції — які переходи її використовують.
     */
    public String structure() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Позицій: %d, переходів: %d%n%nПЕРЕХОДИ%n", places.size(), transitions.size()));
        Map<Place, List<String>> use = new LinkedHashMap<>();
        for (Place p : places) use.put(p, new ArrayList<>());
        for (Transition t : transitions) {
            List<String> take = new ArrayList<>(), put = new ArrayList<>(), check = new ArrayList<>();
            for (int i = 0; i < t.inPlaces.size(); i++) {
                Place p = t.inPlaces.get(i);
                int k = t.inMult.get(i);
                String pk = p.name + (k > 1 ? "×" + k : "");
                if (isTest(t, p, k)) { check.add(p.name + " ≥ " + k); use.get(p).add(t.name + " перевіряє ≥ " + k); }
                else { take.add(pk); use.get(p).add(t.name + " забирає"); }
            }
            for (int i = 0; i < t.outPlaces.size(); i++) {
                Place p = t.outPlaces.get(i);
                int k = t.outMult.get(i);
                if (isTest(t, p, k)) continue;
                put.add(p.name + (k > 1 ? "×" + k : ""));
                use.get(p).add(t.name + " додає");
            }
            sb.append(String.format("  %-10s забирає з %s; додає в %s%s%n", t.name, take, put,
                check.isEmpty() ? "" : "; умова " + check));
        }
        sb.append(String.format("%nПОЗИЦІЇ (початкове маркірування: хто використовує)%n"));
        for (Place p : places) sb.append(String.format("  %-8s %2d: %s%n", p.name, p.marking, String.join(", ", use.get(p))));
        return sb.toString();
    }

    private boolean isTest(Transition t, Place p, int k) {
        return tests.contains(new TestArc(t, p, k));
    }
}
