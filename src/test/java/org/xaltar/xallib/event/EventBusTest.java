package org.xaltar.xallib.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class EventBusTest {
    record Ping(String message) {
    }

    record Pong(String message) {
    }

    @Test
    void dispatchesByTypeAndPriority() throws Exception {
        EventBus bus = new EventBus();
        List<String> order = new ArrayList<>();
        EventBus.Subscription low = bus.subscribe(
                Ping.class, EventBus.PRIORITY_LOW, event -> order.add("low:" + event.message()));
        EventBus.Subscription high = bus.subscribe(
                Ping.class, EventBus.PRIORITY_HIGH, event -> order.add("high:" + event.message()));
        EventBus.Subscription normal =
                bus.subscribe(Ping.class, event -> order.add("normal:" + event.message()));
        bus.subscribe(Pong.class, event -> order.add("pong"));
        bus.post(new Ping("a"));
        assertEquals(List.of("high:a", "normal:a", "low:a"), order);
        low.close();
        high.close();
        normal.close();
        bus.post(new Ping("b"));
        assertEquals(3, order.size());
    }

    @Test
    void subscribersToSuperTypeReceiveEvents() {
        EventBus bus = new EventBus();
        List<Object> received = new ArrayList<>();
        bus.subscribe(Object.class, received::add);
        Ping ping = new Ping("x");
        bus.post(ping);
        assertEquals(List.of(ping), received);
    }

    @Test
    void isolatesListenerFailures() {
        EventBus bus = new EventBus();
        List<Throwable> errors = new ArrayList<>();
        bus.setErrorHandler(errors::add);
        List<String> called = new ArrayList<>();
        bus.subscribe(Ping.class, EventBus.PRIORITY_HIGH, event -> {
            throw new IllegalStateException("boom");
        });
        bus.subscribe(Ping.class, event -> called.add(event.message()));
        bus.post(new Ping("ok"));
        assertEquals(List.of("ok"), called);
        assertEquals(1, errors.size());
        assertInstanceOf(IllegalStateException.class, errors.get(0));
    }
}
