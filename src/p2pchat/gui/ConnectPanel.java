package p2pchat.gui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;

// Shown in the main panel while there is no connection: host a chat or join one.
final class ConnectPanel extends JPanel {
    interface Handler {
        void host(String portText);

        void join(String hostText, String portText);
    }

    private static final int WIDTH = 440;

    private final HintTextField hostPort = new HintTextField("Port (optional)", 8);
    private final HintTextField joinHost = new HintTextField("IP address or host name", 10);
    private final HintTextField joinPort = new HintTextField("Port", 5);
    private final JLabel message = new JLabel(" ");

    ConnectPanel(Handler handler) {
        super(new GridBagLayout());
        setOpaque(false);

        JLabel title = label("Start a chat", Font.BOLD, 24f, Theme.TEXT);
        JLabel subtitle = label("Host a chat and let your peer join, or join your peer's chat.", Font.PLAIN, 13f, Theme.MUTED);

        // --- host section
        RoundedPanel host = section("Host a chat",
                "Wait for someone to join you. Leave the port empty and a free one is picked for you.");
        FlatButton hostButton = new FlatButton("Host", FlatButton.Kind.PRIMARY);
        hostButton.setPreferredSize(new Dimension(90, 38));
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(12, 0, 0, 8);
        host.add(hostPort, c);
        c.weightx = 0;
        c.insets = new Insets(12, 0, 0, 0);
        host.add(hostButton, c);
        fixWidth(host);

        // --- join section
        RoundedPanel join = section("Join a chat", "Connect to someone who is hosting.");
        FlatButton joinButton = new FlatButton("Join", FlatButton.Kind.PRIMARY);
        joinButton.setPreferredSize(new Dimension(90, 38));
        c = new GridBagConstraints();
        c.gridy = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(12, 0, 0, 8);
        join.add(joinHost, c);
        c.weightx = 0;
        join.add(joinPort, c);
        c.insets = new Insets(12, 0, 0, 0);
        join.add(joinButton, c);
        fixWidth(join);

        JLabel or = label("or", Font.PLAIN, 12f, Theme.MUTED);

        message.setFont(Theme.font(Font.PLAIN, 13f));
        message.setVerticalAlignment(SwingConstants.TOP);
        message.setHorizontalAlignment(SwingConstants.CENTER);
        message.setPreferredSize(new Dimension(WIDTH, 48));
        message.setMaximumSize(new Dimension(WIDTH, 48));
        message.setAlignmentX(Component.CENTER_ALIGNMENT);

        Runnable doHost = () -> {
            clearMessage();
            handler.host(hostPort.getText());
        };
        Runnable doJoin = () -> {
            clearMessage();
            handler.join(joinHost.getText(), joinPort.getText());
        };
        hostPort.addActionListener(e -> doHost.run());
        hostButton.addActionListener(e -> doHost.run());
        joinHost.addActionListener(e -> joinPort.requestFocusInWindow());
        joinPort.addActionListener(e -> doJoin.run());
        joinButton.addActionListener(e -> doJoin.run());

        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.add(title);
        column.add(Box.createVerticalStrut(4));
        column.add(subtitle);
        column.add(Box.createVerticalStrut(24));
        column.add(host);
        column.add(Box.createVerticalStrut(8));
        column.add(or);
        column.add(Box.createVerticalStrut(8));
        column.add(join);
        column.add(Box.createVerticalStrut(14));
        column.add(message);
        add(column);      // GridBagLayout keeps it in the middle, also when the window is resized
    }

    // Shows a line under the two sections: a problem (red) or just information (grey).
    void showMessage(String text, boolean problem) {
        message.setForeground(problem ? Theme.DANGER : Theme.MUTED);
        message.setText(Theme.wrappedCentered(text, WIDTH - 20));
    }

    void clearMessage() {
        message.setText(" ");
    }

    void focusFirstField() {
        hostPort.requestFocusInWindow();
    }

    // A rounded box with a title and a description in its first two rows.
    private static RoundedPanel section(String title, String description) {
        RoundedPanel box = new RoundedPanel(new GridBagLayout(), Theme.PANEL_ALT, 16);
        box.setBorder(new EmptyBorder(16, 18, 16, 18));
        box.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel t = new JLabel(title);
        t.setFont(Theme.font(Font.BOLD, 15f));
        t.setForeground(Theme.TEXT);
        JLabel d = new JLabel(Theme.wrapped(description, WIDTH - 40 - 20));
        d.setFont(Theme.font(Font.PLAIN, 12f));
        d.setForeground(Theme.MUTED);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridwidth = GridBagConstraints.REMAINDER;
        c.anchor = GridBagConstraints.WEST;
        c.gridy = 0;
        c.insets = new Insets(0, 0, 4, 0);
        box.add(t, c);
        c.gridy = 1;
        c.insets = new Insets(0, 0, 0, 0);
        box.add(d, c);
        return box;
    }

    private static void fixWidth(JComponent component) {
        Dimension d = component.getPreferredSize();
        component.setPreferredSize(new Dimension(WIDTH, d.height));
        component.setMaximumSize(new Dimension(WIDTH, d.height));
    }

    private static JLabel label(String text, int style, float size, java.awt.Color color) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setFont(Theme.font(style, size));
        l.setForeground(color);
        l.setAlignmentX(Component.CENTER_ALIGNMENT);
        return l;
    }
}
