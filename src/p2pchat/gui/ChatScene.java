package p2pchat.gui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Font;
import java.nio.file.Path;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import p2pchat.Config;
import p2pchat.model.ChatHistory;
import p2pchat.model.Contact;
import p2pchat.model.Message;
import p2pchat.network.ConnectionException;
import p2pchat.network.ConnectionManager;
import p2pchat.network.ConnectionState;
import p2pchat.network.DisconnectReason;
import p2pchat.storage.ContactStorage;

/**
 * The second screen. Contacts on the left, the status bar on top and the main panel in the middle.
 * The main panel shows one of three pages depending on the connection state:
 * host/join (no connection), waiting (listening or connecting) and the chat itself (connected).
 *
 * This class is the glue between the widgets and the backend (ConnectionManager, ContactBook).
 * All backend callbacks arrive on the Swing thread (see ConnectionManager.swingListener).
 */
final class ChatScene extends JPanel {
    private static final String OFFLINE = "offline", WAITING = "waiting", CHAT = "chat";

    private final String username;
    private final ContactBook contactBook;
    private final ChatHistory history = new ChatHistory();
    private final ConnectionManager manager;

    private final StatusBar statusBar;
    private final ContactsPanel contactsPanel;
    private final CardLayout pages = new CardLayout();
    private final RoundedPanel mainPanel = new RoundedPanel(pages, Theme.PANEL, Theme.ARC);   // holds the three pages
    private final ConnectPanel connectPanel;
    private final WaitingPanel waitingPanel;
    private final ChatView chatView = new ChatView();
    private final InputBar inputBar;
    private final JLabel chatTitle = new JLabel("Chat");
    private final FlatButton saveContactButton = new FlatButton("Save as contact", FlatButton.Kind.SECONDARY);

    // What we know about the current connection. The backend does not tell us, so we remember what we did.
    private ConnectionState state = ConnectionState.DISCONNECTED;
    private boolean hosting;
    private int hostPort;
    private String joinHost;      // set if we joined somebody, null otherwise
    private int joinPort;
    private String peerName;

    /**
     * @param dir      the folder of the contact file (contacts_&lt;username&gt;.json)
     * @param onQuit   called by the Quit button
     */
    ChatScene(String username, Path dir, Runnable onQuit) {
        super(new BorderLayout(12, 12));
        this.username = username;
        setBackground(Theme.BG);
        setOpaque(true);
        setBorder(new EmptyBorder(12, 12, 12, 12));

        statusBar = new StatusBar(username);
        contactBook = new ContactBook(dir.resolve(ContactStorage.fileNameFor(username)));
        String loadWarning = contactBook.load();

        contactsPanel = new ContactsPanel(contactBook, this::joinContact, statusBar, this::updateSaveButton, onQuit);
        connectPanel = new ConnectPanel(new ConnectPanel.Handler() {
            @Override public void host(String portText) { startHost(portText); }

            @Override public void join(String hostText, String portText) { startJoin(hostText, portText); }
        });
        waitingPanel = new WaitingPanel(this::cancelWaiting);
        inputBar = new InputBar(this::send, this::disconnect);

        mainPanel.add(connectPanel, OFFLINE);
        mainPanel.add(waitingPanel, WAITING);
        mainPanel.add(buildChatPage(), CHAT);

        JPanel right = new JPanel(new BorderLayout(0, 12));
        right.setOpaque(false);
        right.add(statusBar, BorderLayout.NORTH);
        right.add(mainPanel, BorderLayout.CENTER);

        add(contactsPanel, BorderLayout.WEST);
        add(right, BorderLayout.CENTER);

        manager = new ConnectionManager(username, ConnectionManager.swingListener(
                this::onState, this::onPeerConnected, this::onMessage, this::onDisconnected, this::onError));

        refreshStatus();
        if (loadWarning != null) {
            statusBar.error(loadWarning);
        }
    }

    private JPanel buildChatPage() {
        chatTitle.setFont(Theme.font(Font.BOLD, 15f));
        chatTitle.setForeground(Theme.TEXT);
        saveContactButton.setPreferredSize(new java.awt.Dimension(130, 30));
        saveContactButton.setToolTipText("Add this peer to your contacts");
        saveContactButton.setVisible(false);
        saveContactButton.addActionListener(e -> contactsPanel.showAddForm(peerName, joinHost, String.valueOf(joinPort)));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(new CompoundBorder(new MatteBorder(0, 0, 1, 0, Theme.BORDER), new EmptyBorder(10, 18, 10, 14)));
        header.add(chatTitle, BorderLayout.WEST);
        header.add(saveContactButton, BorderLayout.EAST);

        JPanel page = new JPanel(new BorderLayout());
        page.setOpaque(false);
        page.add(header, BorderLayout.NORTH);
        page.add(chatView, BorderLayout.CENTER);
        page.add(inputBar, BorderLayout.SOUTH);
        return page;
    }

    // Called when the window closes: ends a running connection politely.
    void shutdown() {
        manager.disconnect();
    }

    // ------------------------------------------------------------------ user actions

    private void startHost(String portText) {
        int port;
        try {
            port = InputChecks.parseHostPort(portText);
        } catch (InputException e) {
            reportProblem(e.getMessage());
            return;
        }
        try {
            hostPort = manager.startHosting(port);
            hosting = true;
            joinHost = null;
        } catch (ConnectionException e) {
            reportProblem(e.getMessage());
        }
    }

    private void startJoin(String hostText, String portText) {
        String host;
        int port;
        try {
            host = InputChecks.parseHost(hostText);
            port = InputChecks.parseJoinPort(portText);
        } catch (InputException e) {
            reportProblem(e.getMessage());
            return;
        }
        join(host, port);
    }

    private void joinContact(Contact contact) {
        join(contact.getHost(), contact.getPort());
    }

    private void join(String host, int port) {
        try {
            manager.connect(host, port, Config.CONNECT_TIMEOUT_MS);
            // Only remember it once the backend accepted the request; callbacks come later on this thread.
            joinHost = host;
            joinPort = port;
            hosting = false;
        } catch (ConnectionException e) {
            reportProblem(e.getMessage());
        }
    }

    private void cancelWaiting() {
        String text = state == ConnectionState.LISTENING ? "Stopped waiting for a peer." : "Connection attempt cancelled.";
        manager.disconnect();
        connectPanel.showMessage(text, false);
    }

    private void disconnect() {
        manager.disconnect();
    }

    // Returns true if the message went out (then the input field is cleared).
    private boolean send(String text) {
        try {
            Message sent = manager.sendChat(text);
            history.add(sent);
            chatView.addMessage(sent, true);
            return true;
        } catch (ConnectionException e) {
            statusBar.error(e.getMessage());
            return false;
        }
    }

    private void reportProblem(String text) {
        statusBar.error(text);
        if (state == ConnectionState.DISCONNECTED) {
            connectPanel.showMessage(text, true);
        }
    }

    // ------------------------------------------------------------------ backend callbacks (Swing thread)

    void onState(ConnectionState newState) {
        state = newState;
        switch (newState) {
            case DISCONNECTED -> {
                hosting = false;
                joinHost = null;
                peerName = null;
                saveContactButton.setVisible(false);
                pages.show(mainPanel, OFFLINE);
                connectPanel.focusFirstField();
            }
            case LISTENING -> {
                waitingPanel.show("Waiting for a peer\u2026",
                        "Listening on port " + hostPort + ". Your peer joins this computer on that port.");
                pages.show(mainPanel, WAITING);
            }
            case CONNECTING -> {
                if (hosting) {
                    waitingPanel.show("A peer is connecting\u2026", "Exchanging greetings.");
                } else {
                    waitingPanel.show("Connecting\u2026", "Reaching " + joinHost + ":" + joinPort);
                }
                pages.show(mainPanel, WAITING);
            }
            case CONNECTED -> {
                pages.show(mainPanel, CHAT);
                inputBar.focusField();
            }
        }
        refreshStatus();
    }

    void onPeerConnected(String name) {
        peerName = name;
        history.clear();
        chatView.clear();
        inputBar.clear();
        chatView.addNotice("Connected with " + name + ".");
        chatTitle.setText("Chatting with " + name);
        updateSaveButton();
        statusBar.info("Connected with " + name + ".");
        refreshStatus();
        inputBar.focusField();
    }

    void onMessage(Message message) {
        history.add(message);
        chatView.addMessage(message, false);
    }

    void onDisconnected(DisconnectReason reason) {
        String text = Texts.disconnectNotice(reason, peerName);
        boolean problem = Texts.isProblem(reason);
        connectPanel.showMessage(text, problem);
        if (problem) {
            statusBar.error(text);
        } else {
            statusBar.info(text);
        }
    }

    void onError(String message) {
        connectPanel.showMessage(message, true);
        statusBar.error(message);
    }

    // ------------------------------------------------------------------ helpers

    // "Save as contact" only makes sense if we joined an address that is not in the list yet.
    private void updateSaveButton() {
        boolean show = state == ConnectionState.CONNECTED && joinHost != null && peerName != null
                && !contactBook.hasAddress(joinHost, joinPort);
        saveContactButton.setVisible(show);
    }

    private String endpoint() {
        if (joinHost != null) {
            return "joined " + joinHost + ":" + joinPort;
        }
        if (hosting) {
            return "hosting on port " + hostPort;
        }
        return null;
    }

    private void refreshStatus() {
        statusBar.setState(state, Texts.statusDetail(state, peerName, endpoint()));
    }
}
