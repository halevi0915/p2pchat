package p2pchat.network;

import java.io.IOException;
import java.io.Reader;

/**
 * Reads '\n' terminated lines with a length limit.
 *
 * <p>{@code BufferedReader.readLine()} has no limit, so a misbehaving peer could make us
 * allocate unbounded memory by never sending a newline. This class keeps at most
 * {@code maxLength} characters and skips the rest of an oversized line (this is the Java
 * replacement for Roomy's {@code recv(MAX_MSG_SIZE)} + buffer split).
 * The reader should be buffered, it is read one character at a time.
 */
final class LineReader {
    private final Reader reader;
    private final int maxLength;

    LineReader(Reader reader, int maxLength) {
        this.reader = reader;
        this.maxLength = maxLength;
    }

    /**
     * @return the next line without its line ending, or {@code null} at end of stream
     *         (a final line without '\n' is discarded: the peer died in the middle of it)
     * @throws LineTooLongException the line was too long; it is skipped, the next call continues after it
     * @throws IOException the stream failed or the socket timeout expired
     */
    String readLine() throws IOException, LineTooLongException {
        StringBuilder line = new StringBuilder();
        boolean tooLong = false;
        int c;
        while ((c = reader.read()) != -1) {
            if (c == '\n') {
                if (tooLong) {
                    throw new LineTooLongException(maxLength);
                }
                int len = line.length();
                if (len > 0 && line.charAt(len - 1) == '\r') {   // tolerate CRLF (telnet, Windows tools)
                    line.setLength(len - 1);
                }
                return line.toString();
            }
            if (!tooLong) {
                if (line.length() >= maxLength) {
                    tooLong = true;
                    line.setLength(0);                            // free the memory, keep skipping
                } else {
                    line.append((char) c);
                }
            }
        }
        return null;
    }
}
