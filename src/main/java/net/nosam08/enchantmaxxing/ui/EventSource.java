package net.nosam08.enchantmaxxing.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A minimal list of listeners for one kind of component event. */
public class EventSource<T> {
    private final List<T> subscribers = new ArrayList<>();

    public void subscribe(T subscriber) {
        this.subscribers.add(subscriber);
    }

    public void unsubscribe(T subscriber) {
        this.subscribers.remove(subscriber);
    }

    List<T> subscribers() {
        return Collections.unmodifiableList(this.subscribers);
    }
}
