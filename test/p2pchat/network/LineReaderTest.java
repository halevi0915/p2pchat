package p2pchat.network;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class LineReaderTest {

    private static LineReader readerFor(String text, int max) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        return new LineReader(new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8), max);
    }

    @Test
    void splitsLinesAtNewline() throws Exception {
        LineReader r = readerFor("one\ntwo\nthree\n", 100);
        assertEquals("one", r.readLine());
        assertEquals("two", r.readLine());
        assertEquals("three", r.readLine());
        assertNull(r.readLine());
    }

    @Test
    void toleratesCrLf() throws Exception {
        LineReader r = readerFor("one\r\ntwo\r\n", 100);
        assertEquals("one", r.readLine());
        assertEquals("two", r.readLine());
    }

    @Test
    void emptyLinesAreReturnedAsEmptyStrings() throws Exception {
        LineReader r = readerFor("\n\nx\n", 100);
        assertEquals("", r.readLine());
        assertEquals("", r.readLine());
        assertEquals("x", r.readLine());
    }

    @Test
    void endOfStreamGivesNull() throws Exception {
        assertNull(readerFor("", 100).readLine());
    }

    @Test
    void unfinishedLastLineIsDiscarded() throws Exception {
        LineReader r = readerFor("complete\npartial", 100);
        assertEquals("complete", r.readLine());
        assertNull(r.readLine());
    }

    @Test
    void decodesUtf8() throws Exception {
        assertEquals("Árvíztűrő tükörfúrógép ✓", readerFor("Árvíztűrő tükörfúrógép ✓\n", 100).readLine());
    }

    @Test
    void lineOfExactlyMaxLengthIsAccepted() throws Exception {
        String line = "x".repeat(10);
        assertEquals(line, readerFor(line + "\n", 10).readLine());
    }

    @Test
    void tooLongLineIsSkippedAndReadingContinues() throws Exception {
        LineReader r = readerFor("ok1\n" + "x".repeat(50) + "\nok2\n", 10);
        assertEquals("ok1", r.readLine());
        assertThrows(LineTooLongException.class, r::readLine);
        assertEquals("ok2", r.readLine());
        assertNull(r.readLine());
    }

    @Test
    void tooLongLineAtEndOfStreamGivesNull() throws Exception {
        LineReader r = readerFor("y".repeat(50), 10);
        assertNull(r.readLine());
    }
}
