package p2pchat.model;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ChatHistoryTest {

    @Test
    void keepsOrder() {
        ChatHistory history = new ChatHistory();
        Message first = new Message("a", "1", 1);
        Message second = new Message("b", "2", 2);
        history.add(first);
        history.add(second);
        assertEquals(List.of(first, second), history.getAll());
        assertEquals(2, history.size());
    }

    @Test
    void clearEmptiesIt() {
        ChatHistory history = new ChatHistory();
        history.add(new Message("a", "1", 1));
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

    @Test
    void concurrentAddOperations() throws InterruptedException {
        ChatHistory history = new ChatHistory();
        int numThreads = 50;
        int messagesPerThread = 100;
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(numThreads);

        for (int i = 0; i < numThreads; i++) {
            final int threadId = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    for (int j = 0; j < messagesPerThread; j++) {
                        history.add(new Message("user" + threadId, "msg" + j, System.currentTimeMillis()));
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }
        startLatch.countDown();
        assertTrue(doneLatch.await(5, TimeUnit.SECONDS));
        assertEquals(numThreads * messagesPerThread, history.size());
        executor.shutdown();
    }

    @Test
    void concurrentAddAndReadOperations() throws InterruptedException {
        ChatHistory history = new ChatHistory();
        int numThreads = 10;
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(numThreads);

        // Writers
        for (int i = 0; i < numThreads / 2; i++) {
            final int writerId = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    for (int j = 0; j < 50; j++) {
                        history.add(new Message("writer" + writerId, "msg" + j, System.currentTimeMillis()));
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        // Readers
        for (int i = 0; i < numThreads / 2; i++) {
            final int readerId = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    for (int j = 0; j < 100; j++) {
                        history.getAll();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        assertTrue(doneLatch.await(5, TimeUnit.SECONDS));
        executor.shutdown();
    }
}
