package p2pchat.gui;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.event.ActionListener;
import java.util.function.Predicate;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import p2pchat.Config;

// The row under the chat history: message field, Send and Disconnect.
final class InputBar extends JPanel {
    private final HintTextField field = new HintTextField("Type a message\u2026", 20);

    /**
     * @param onSend       gets the text; returns true if it was sent (then the field is cleared)
     * @param onDisconnect called when the user wants to leave the chat
     */
    InputBar(Predicate<String> onSend, Runnable onDisconnect) {
        super(new BorderLayout(8, 0));
        setOpaque(false);
        setBorder(new EmptyBorder(8, 12, 12, 12));

        field.setMaxLength(Config.MAX_TEXT_LENGTH);
        FlatButton send = new FlatButton("Send", FlatButton.Kind.PRIMARY);
        FlatButton disconnect = new FlatButton("Disconnect", FlatButton.Kind.DANGER);

        ActionListener doSend = e -> {
            String text = field.getText().strip();
            if (text.isEmpty()) {
                return;
            }
            if (onSend.test(text)) {
                field.setText("");
            }
            field.requestFocusInWindow();
        };
        field.addActionListener(doSend);
        send.addActionListener(doSend);
        disconnect.addActionListener(e -> onDisconnect.run());

        JPanel buttons = new JPanel(new GridLayout(1, 0, 8, 0));
        buttons.setOpaque(false);
        buttons.add(send);
        buttons.add(disconnect);

        add(field, BorderLayout.CENTER);
        add(buttons, BorderLayout.EAST);
    }

    void focusField() {
        field.requestFocusInWindow();
    }

    void clear() {
        field.setText("");
    }
}
