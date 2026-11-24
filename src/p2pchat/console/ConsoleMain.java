package p2pchat.console;

import p2pchat.Config;
import p2pchat.Log;
import p2pchat.model.Message;
import p2pchat.model.Username;
import p2pchat.network.ConnectionException;
import p2pchat.network.ConnectionListener;
import p2pchat.network.ConnectionManager;
import p2pchat.network.ConnectionState;
import p2pchat.network.DisconnectReason;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Throwaway test harness for the network layer (phase 4) - no GUI.
 * Start it in two terminals, host in one, connect from the other:
 * <pre>
 *   terminal 1:  /host 5001
 *   terminal 2:  /connect 127.0.0.1 5001
 * </pre>
 * Any line that does not start with '/' is sent as a chat message.
 * Chat output goes to stdout, log lines (see {@link Log}) go to stderr.
 */
public final class ConsoleMain {

    private ConsoleMain() {}

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));

        String name = args.length > 0 ? args[0] : null;
        while (!Username.isValid(name)) {
            System.out.print("User name (" + Username.RULES + "): ");
            System.out.flush();
            String line = in.readLine();
            if (line == null) {
                return;
            }
            name = line.trim();
        }

        ConnectionManager manager = new ConnectionManager(name, new PrintingListener());
        System.out.println("Hello " + name + "! Type /help for the commands.");

        String line;
        while ((line = in.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (!line.startsWith("/")) {
                try {
                    Message sent = manager.sendChat(line);
                    System.out.println("[me] " + sent.getText());
                } catch (ConnectionException e) {
                    System.out.println("! " + e.getMessage());
                }
                continue;
            }
            if (!handleCommand(manager, line)) {
                break;
            }
        }
        manager.disconnect();   // also reached on end of input (Ctrl+D / Ctrl+Z)
    }

    /** @return false when the program should exit */
    private static boolean handleCommand(ConnectionManager manager, String line) {
        String[] part = line.split("\\s+");
        try {
            switch (part[0]) {
                case "/host" -> {
                    if (part.length != 2) {
                        System.out.println("usage: /host <port>");
                    } else {
                        manager.startHosting(Integer.parseInt(part[1]));
                    }
                }
                case "/connect" -> {
                    if (part.length != 3) {
                        System.out.println("usage: /connect <host> <port>");
                    } else {
                        manager.connect(part[1], Integer.parseInt(part[2]), Config.CONNECT_TIMEOUT_MS);
                    }
                }
                case "/disconnect" -> manager.disconnect();
                case "/state" -> System.out.println("state: " + manager.getState());
                case "/help" -> System.out.println(
                        "/host <port>  /connect <host> <port>  /disconnect  /state  /quit   (other text = chat message)");
                case "/quit" -> {
                    return false;
                }
                default -> System.out.println("unknown command, try /help");
            }
        } catch (NumberFormatException e) {
            System.out.println("! the port must be a number");
        } catch (ConnectionException e) {
            System.out.println("! " + e.getMessage());
        }
        return true;
    }

    /** Prints every event. Called from background threads, which is fine for System.out. */
    private static final class PrintingListener implements ConnectionListener {
        @Override
        public void onStateChanged(ConnectionState state) {
            System.out.println("* state: " + state);
        }

        @Override
        public void onPeerConnected(String peerName) {
            System.out.println("* connected with " + peerName);
        }

        @Override
        public void onMessageReceived(Message message) {
            System.out.println("[" + message.getSender() + "] " + message.getText());
        }

        @Override
        public void onDisconnected(DisconnectReason reason) {
            String text = switch (reason) {
                case LOCAL_CLOSE -> "you closed the connection";
                case PEER_LEFT -> "the other side left";
                case CONNECTION_LOST -> "connection lost (the other side vanished)";
            };
            System.out.println("* " + text);
        }

        @Override
        public void onError(String message) {
            System.out.println("! " + message);
        }
    }
}
