package petri;

import java.util.ArrayList;
import java.util.List;

/** Стохастична мережа Петрі: позиції, переходи та дуги з кратностями. */
public class PetriNet {
    final List<Place> places = new ArrayList<>();
    final List<Transition> transitions = new ArrayList<>();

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
    }

    public List<Place> places() {
        return places;
    }

    public List<Transition> transitions() {
        return transitions;
    }
}
