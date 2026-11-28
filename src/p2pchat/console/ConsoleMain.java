package p2pchat.console;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import p2pchat.Config;
import p2pchat.model.ChatHistory;
import p2pchat.model.Contact;
import p2pchat.model.ContactList;
import p2pchat.model.Message;
import p2pchat.model.Username;
import p2pchat.network.ConnectionException;
import p2pchat.network.ConnectionListener;
import p2pchat.network.ConnectionManager;
import p2pchat.network.ConnectionState;
import p2pchat.network.DisconnectReason;
import p2pchat.storage.ContactStorage;
import p2pchat.storage.StorageException;

/**
 * Console client: every feature of the backend can be used from the terminal, without the GUI.
 * Start it in two terminals, host in one, connect from the other:
 *   terminal 1:  /host 5001
 *   terminal 2:  /connect 127.0.0.1 5001
 * Any line that does not start with '/' is sent as a chat message. Type /help for all commands.
 * Chat output goes to stdout, log lines (see p2pchat.Log) go to stderr.
 *
 * Contacts are loaded from contacts_<username>.json in the working directory at start
 * and saved automatically after every change.
 */
public final class ConsoleMain {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());

    private static final String HELP = String.join("\n",
            "Connection:  /host [port]  /connect <host> <port>   /call <contact>   /disconnect   /state",
            "Contacts:    /contacts   /add <name> <host> <port>   /del <name>",
            "Chat:        /history   /clear          (any other text is sent as a message)",
            "Other:       /help   /quit");

    private final BufferedReader in;
    private final PrintStream out;
    private final ConnectionManager manager;
    private final ContactStorage storage = new ContactStorage();
    private final Path contactsFile;

    /** Thread-safe: callbacks run from background threads but ChatHistory handles synchronization. */
    private final ChatHistory history = new ChatHistory();
    /** Only used by the main (command) thread. */
    private final ContactList contacts;

    /**
     * @param directory where the contacts file lives
     */
    ConsoleMain(String username, BufferedReader in, PrintStream out, Path directory) {
        this.in = in;
        this.out = out;
        this.manager = new ConnectionManager(username, new PrintingListener());
        this.contactsFile = directory.resolve(ContactStorage.fileNameFor(username));
        this.contacts = loadContacts();
    }

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));

        String name = args.length > 0 ? args[0] : null;
        while (!Username.isValid(name)) {
            System.out.print("User name (" + Username.RULES + "): ");
            System.out.flush();
            String line = in.readLine();
            if (line == null) { return; }
            name = line.trim();
        }
        new ConsoleMain(name, in, System.out, Path.of(".")).run();
    }

    /** Reads commands until /quit or end of input (Ctrl+D), then closes the connection. */
    void run() throws IOException {
        out.println("Hello " + manager.getUsername() + "! Type /help for the commands.");

        String line;
        while ((line = in.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) { continue; }
            if (line.startsWith("/")) {
                if (!handleCommand(line)) { break; }
            } 
            else { sendChat(line); }
        }
        manager.disconnect();
    }

    // ------------------------------------------------------------------ commands

    /**
     * @return false when the program should exit
     */
    private boolean handleCommand(String line) {
        String[] part = line.split("\\s+");
        try {
            switch (part[0]) {
                case "/host" -> {
                    int port;
                    if (part.length == 1) {
                        port = 0;  // auto-assign
                    } else if (hasArgs(part, 1, "/host <port>")) {
                        try {
                            port = Integer.parseInt(part[1]);
                        } catch (NumberFormatException e) {
                            out.println("the port must be a number");
                            break;
                        }
                    } else {
                        out.println("usage: /host [port]");
                        break;
                    }
                    manager.startHosting(port);
                }
                case "/connect" -> {
                    if (hasArgs(part, 2, "/connect <host> <port>")) {
                        manager.connect(part[1], Integer.parseInt(part[2]), Config.CONNECT_TIMEOUT_MS);
                    }
                }
                case "/call" -> {
                    if (hasArgs(part, 1, "/call <contact>")) {
                        callContact(part[1]);
                    }
                }
                case "/disconnect" -> manager.disconnect();
                case "/state" -> out.println("state: " + manager.getState());

                case "/contacts" -> listContacts();
                case "/add" -> {
                    if (hasArgs(part, 3, "/add <name> <host> <port>")) {
                        addContact(part[1], part[2], Integer.parseInt(part[3]));
                    }
                }
                case "/del" -> {
                    if (hasArgs(part, 1, "/del <name>")) {
                        deleteContact(part[1]);
                    }
                }

                case "/history" -> showHistory();
                case "/clear" -> {
                    synchronized (history) {
                        history.clear();
                    }
                    out.println("history cleared");
                }

                case "/help" -> out.println(HELP);
                case "/quit" -> {
                    return false;
                }
                default -> out.println("unknown command, try /help");
            }
        } catch (NumberFormatException e) {
            out.println("! the port must be a number");
        } catch (ConnectionException e) {
            out.println("! " + e.getMessage());
        }
        return true;
    }

    // Checks the number of arguments after the command word; prints the usage if it is wrong.
    private boolean hasArgs(String[] part, int expected, String usage) {
        if (part.length - 1 == expected) {
            return true;
        }
        out.println("usage: " + usage);
        return false;
    }

    private void sendChat(String text) {
        try {
            Message sent = manager.sendChat(text);
            record(sent);
            out.println("[me] " + sent.getText());
        } catch (ConnectionException e) {
            out.println("! " + e.getMessage());
        }
    }

    private void callContact(String name) throws ConnectionException {
        Contact contact = contacts.findByName(name);
        if (contact == null) {
            out.println("! No contact named '" + name + "'");
            return;
        }
        manager.connect(contact.getHost(), contact.getPort(), Config.CONNECT_TIMEOUT_MS);
    }

    // ------------------------------------------------------------------ contacts

    private ContactList loadContacts() {
        try {
            ContactList loaded = storage.load(contactsFile);
            if (!loaded.isEmpty()) {
                out.println("Loaded " + loaded.size() + " contact(s) from " + contactsFile.getFileName());
            }
            return loaded;
        } catch (StorageException e) {
            out.println("! " + e.getMessage());
            out.println("! Starting with an empty contact list.");
            return new ContactList();
        }
    }

    private void saveContacts() {
        try {
            storage.save(contactsFile, contacts);
        } catch (StorageException e) {
            out.println("! " + e.getMessage());
        }
    }

    private void listContacts() {
        if (contacts.isEmpty()) {
            out.println("(no contacts)");
            return;
        }
        int i = 1;
        for (Contact c : contacts.getAll()) {
            out.println(i++ + ". " + c.getName() + "  " + c.getHost() + ":" + c.getPort());
        }
    }

    private void addContact(String name, String host, int port) {
        Contact contact;
        try {
            contact = new Contact(name, host, port);
        } catch (IllegalArgumentException e) {
            out.println("! " + e.getMessage());
            return;
        }
        if (!contacts.add(contact)) {
            out.println("! A contact named '" + name + "' already exists");
            return;
        }
        saveContacts();
        out.println("added " + contact);
    }

    private void deleteContact(String name) {
        if (!contacts.remove(name)) {
            out.println("! No contact named '" + name + "'");
            return;
        }
        saveContacts();
        out.println("removed " + name);
    }

    // ------------------------------------------------------------------ history

    private void record(Message message) {
        history.add(message);
    }

    private void showHistory() {
        List<Message> all = history.getAll();
        if (all.isEmpty()) {
            out.println("(no messages yet)");
            return;
        }
        for (Message m : all) {
            out.println(TIME.format(Instant.ofEpochMilli(m.getTimestamp())) + " " + m.getSender() + ": " + m.getText());
        }
    }

    // ------------------------------------------------------------------ events from the network

    // Prints every event. Called from background threads, which is fine for a PrintStream.
    private final class PrintingListener implements ConnectionListener {
        @Override
        public void onStateChanged(ConnectionState state) {
            out.println("* state: " + state);
        }

        @Override
        public void onPeerConnected(String peerName) {
            out.println("* connected with " + peerName);
        }

        @Override
        public void onMessageReceived(Message message) {
            record(message);
            out.println("[" + message.getSender() + "] " + message.getText());
        }

        @Override
        public void onDisconnected(DisconnectReason reason) {
            String text = switch (reason) {
                case LOCAL_CLOSE -> "you closed the connection";
                case PEER_LEFT -> "the other side left";
                case CONNECTION_LOST -> "connection lost (the other side vanished)";
            };
            out.println("* " + text);
        }

        @Override
        public void onError(String message) {
            out.println("! " + message);
        }
    }
}
