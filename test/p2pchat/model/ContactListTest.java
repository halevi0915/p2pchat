package p2pchat.model;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ContactListTest {

    private static Contact contact(String name) {
        return new Contact(name, "127.0.0.1", 5001);
    }

    @Test
    void startsEmpty() {
        ContactList list = new ContactList();
        assertTrue(list.isEmpty());
        assertEquals(0, list.size());
    }

    @Test
    void addStoresContactsInOrder() {
        ContactList list = new ContactList();
        assertTrue(list.add(contact("alice")));
        assertTrue(list.add(contact("bob")));
        assertEquals(List.of(contact("alice"), contact("bob")), list.getAll());
    }

    @Test
    void duplicateNameIsRejected() {
        ContactList list = new ContactList();
        list.add(contact("alice"));
        assertFalse(list.add(new Contact("alice", "10.0.0.1", 9999)));
        assertEquals(1, list.size());
    }

    @Test
    void duplicateCheckIgnoresLetterCase() {
        ContactList list = new ContactList();
        list.add(contact("Alice"));
        assertFalse(list.add(contact("alice")));
        assertFalse(list.add(contact("ALICE")));
        assertEquals(1, list.size());
    }

    @Test
    void removeExistingAndMissing() {
        ContactList list = new ContactList();
        list.add(contact("alice"));
        assertTrue(list.remove("alice"));
        assertTrue(list.isEmpty());
        assertFalse(list.remove("alice"));
        assertFalse(list.remove(null));
    }

    @Test
    void removeIgnoresLetterCase() {
        ContactList list = new ContactList();
        list.add(contact("Alice"));
        assertTrue(list.remove("aLiCe"));
    }

    @Test
    void findByName() {
        ContactList list = new ContactList();
        Contact alice = contact("Alice");
        list.add(alice);
        assertSame(alice, list.findByName("alice"));
        assertSame(alice, list.findByName("ALICE"));
        assertNull(list.findByName("bob"));
        assertNull(list.findByName(null));
    }

    @Test
    void returnedListCannotBeModified() {
        ContactList list = new ContactList();
        list.add(contact("alice"));
        List<Contact> all = list.getAll();
        assertThrows(UnsupportedOperationException.class, () -> all.add(contact("bob")));
        assertThrows(UnsupportedOperationException.class, all::clear);
    }

    @Test
    void returnedListIsASnapshot() {
        ContactList list = new ContactList();
        list.add(contact("alice"));
        List<Contact> snapshot = list.getAll();
        list.add(contact("bob"));
        assertEquals(1, snapshot.size());
    }

    @Test
    void concurrentAddOperations() throws InterruptedException {
        ContactList list = new ContactList();
        int numThreads = 50;
        int contactsPerThread = 100;
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(numThreads);

        for (int i = 0; i < numThreads; i++) {
            final int threadId = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    for (int j = 0; j < contactsPerThread; j++) {
                        list.add(contact("user" + threadId + "_" + j));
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
        assertEquals(numThreads * contactsPerThread, list.size());
        executor.shutdown();
    }

    @Test
    void concurrentAddAndFindOperations() throws InterruptedException {
        ContactList list = new ContactList();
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
                        list.add(contact("writer" + writerId + "_" + j));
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
                        list.findByName("writer" + readerId);
                        list.getAll();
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
