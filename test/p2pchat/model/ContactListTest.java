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

class ContactListTest {

    private static Contact contact(String name) {
        return new Contact(name, "127.0.0.1", 5001);
    }

    @Test
    void addKeepsInsertionOrder() {
        ContactList list = new ContactList();
        assertTrue(list.isEmpty());
        assertTrue(list.add(contact("alice")));
        assertTrue(list.add(contact("bob")));
        assertEquals(List.of(contact("alice"), contact("bob")), list.getAll());
        assertEquals(2, list.size());
    }

    @Test
    void duplicateNamesAreRejectedIgnoringLetterCase() {
        ContactList list = new ContactList();
        list.add(contact("Alice"));
        assertFalse(list.add(new Contact("alice", "10.0.0.1", 9999)));
        assertFalse(list.add(contact("ALICE")));
        assertEquals(1, list.size());
    }

    @Test
    void removeIgnoresLetterCaseAndReportsMissingNames() {
        ContactList list = new ContactList();
        list.add(contact("Alice"));
        assertTrue(list.remove("aLiCe"));
        assertTrue(list.isEmpty());
        assertFalse(list.remove("alice"));
        assertFalse(list.remove(null));
    }

    @Test
    void findByNameIgnoresLetterCase() {
        ContactList list = new ContactList();
        Contact alice = contact("Alice");
        list.add(alice);
        assertSame(alice, list.findByName("ALICE"));
        assertNull(list.findByName("bob"));
        assertNull(list.findByName(null));
    }

    @Test
    void returnedListIsAnUnmodifiableSnapshot() {
        ContactList list = new ContactList();
        list.add(contact("alice"));
        List<Contact> snapshot = list.getAll();
        assertThrows(UnsupportedOperationException.class, () -> snapshot.add(contact("bob")));
        list.add(contact("bob"));
        assertEquals(1, snapshot.size());
    }

    // Several threads add, find and read at the same time: nothing may be lost and nothing may throw.
    @Test
    void concurrentUseIsSafe() throws Exception {
        ContactList list = new ContactList();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CyclicBarrier start = new CyclicBarrier(8);                // all threads begin at the same moment
        try {
            List<Future<?>> tasks = new ArrayList<>();
            for (int t = 0; t < 8; t++) {
                int thread = t;
                tasks.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < 250; i++) {
                        assertTrue(list.add(contact("t" + thread + "_" + i)));
                        list.findByName("t0_0");
                        list.getAll();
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
        assertEquals(2000, list.size());
    }
}
