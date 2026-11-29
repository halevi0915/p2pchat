package p2pchat.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import p2pchat.model.Username;

// First screen: a black page with one text field asking for the user name.
final class LoginPanel extends JPanel {
    private final HintTextField field = new HintTextField("Username", 16);
    private final JLabel error = new JLabel(" ", SwingConstants.CENTER);
    private final Consumer<String> onLogin;

    LoginPanel(String preset, Consumer<String> onLogin) {
        super(new BorderLayout());
        this.onLogin = onLogin;
        setBackground(Theme.LOGIN_BG);
        setOpaque(true);

        JLabel title = label("P2P Chat", Font.BOLD, 38f, Theme.TEXT);
        JLabel subtitle = label("Direct messages between two computers. No server in between.", Font.PLAIN, 14f, Theme.MUTED);
        JLabel prompt = label("Please enter a username", Font.PLAIN, 15f, Theme.TEXT);
        JLabel rules = label("Allowed: " + Username.RULES, Font.PLAIN, 12f, Theme.MUTED);
        error.setFont(Theme.font(Font.PLAIN, 13f));
        error.setForeground(Theme.DANGER);
        error.setAlignmentX(Component.CENTER_ALIGNMENT);
        error.setPreferredSize(new Dimension(420, 20));
        error.setMaximumSize(new Dimension(420, 20));

        FlatButton go = new FlatButton("\u2192", FlatButton.Kind.PRIMARY);
        go.setFont(Theme.font(Font.BOLD, 18f));
        go.setPreferredSize(new Dimension(52, 40));
        go.setToolTipText("Continue");
        go.addActionListener(e -> submit());
        field.addActionListener(e -> submit());
        Theme.onChange(field, () -> {
            field.setError(false);
            error.setText(" ");
        });
        if (preset != null) {
            field.setText(preset);
        }

        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.add(field, BorderLayout.CENTER);
        row.add(go, BorderLayout.EAST);
        row.setPreferredSize(new Dimension(360, 40));
        row.setMaximumSize(new Dimension(360, 40));
        row.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.add(title);
        column.add(Box.createVerticalStrut(6));
        column.add(subtitle);
        column.add(Box.createVerticalStrut(48));
        column.add(prompt);
        column.add(Box.createVerticalStrut(12));
        column.add(row);
        column.add(Box.createVerticalStrut(10));
        column.add(rules);
        column.add(Box.createVerticalStrut(6));
        column.add(error);

        JPanel center = new JPanel(new GridBagLayout());      // centers the column, also when resized
        center.setOpaque(false);
        center.add(column);

        JLabel footer = label("Version " + GuiMain.VERSION + "  \u00b7  Developed by " + GuiMain.AUTHOR, Font.PLAIN, 11f, Theme.DISABLED);
        footer.setBorder(BorderFactory.createEmptyBorder(0, 0, 14, 0));

        add(center, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
    }

    void focusField() {
        field.requestFocusInWindow();
        field.selectAll();
    }

    private void submit() {
        String problem = InputChecks.usernameError(field.getText());
        if (problem != null) {
            error.setText(problem);
            field.setError(true);
            field.requestFocusInWindow();
            return;
        }
        onLogin.accept(field.getText().trim());
    }

    private static JLabel label(String text, int style, float size, Color color) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setFont(Theme.font(style, size));
        l.setForeground(color);
        l.setAlignmentX(Component.CENTER_ALIGNMENT);
        return l;
    }
}
