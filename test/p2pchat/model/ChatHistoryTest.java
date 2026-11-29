package p2pchat.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ChatHistoryTest {

    @Test
    void keepsOrderAndCanBeCleared() {
        ChatHistory history = new ChatHistory();
        Message first = new Message("a", "1", 1);
        Message second = new Message("b", "2", 2);
        history.add(first);
        history.add(second);
        assertEquals(List.of(first, second), history.getAll());
        assertEquals(2, history.size());

        history.clear();
        assertEquals(0, history.size());
        assertTrue(history.getAll().isEmpty());
    }

    @Test
    void returnedListCannotBeModified() {
        ChatHistory history = new ChatHistory();
        history.add(new Message("a", "1", 1));
        List<Message> all = history.getAll();
        assertThrows(UnsupportedOperationException.class, () -> all.add(new Message("b", "2", 2)));
    }

    @Test
    void rejectsNull() {
        assertThrows(NullPointerException.class, () -> new ChatHistory().add(null));
    }

    // Several threads add and read at the same time: nothing may be lost and nothing may throw.
    @Test
    void concurrentAddsAndReadsAreSafe() throws Exception {
        ChatHistory history = new ChatHistory();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CyclicBarrier start = new CyclicBarrier(8);                // all threads begin at the same moment
        try {
            List<Future<?>> tasks = new ArrayList<>();
            for (int t = 0; t < 8; t++) {
                tasks.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < 2000; i++) {
                        history.add(new Message("u", "m", i));
                        history.getAll();
                    }
                    return null;                          // makes this a Callable, which may throw
                }));
            }
            for (Future<?> task : tasks) {
                task.get(10, TimeUnit.SECONDS);       // rethrows anything a worker thread threw
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals(16000, history.size());
    }
}
