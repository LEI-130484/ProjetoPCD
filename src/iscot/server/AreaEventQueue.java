package iscot.server;

import java.util.LinkedList;
import java.util.Queue;

import iscot.enums.Areas;
import iscot.events.Event;

public class AreaEventQueue {
    private final Areas area;
    private final int capacity;
    private final Queue<Event> queue = new LinkedList<>();

    public AreaEventQueue(Areas area, int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacidade deve ser mais que 0");
        }
        this.area = area;
        this.capacity = capacity;
    }

    public Areas getArea() {
        return area;
    }

    public synchronized void put(Event event) throws InterruptedException {
        while (queue.size() >= capacity) {
            wait();
        }
        queue.offer(event);
        notifyAll();
    }

    public synchronized Event take() throws InterruptedException {
        while (queue.isEmpty()) {
            wait();
        }
        Event event = queue.poll();
        notifyAll();
        return event;
    }
}
