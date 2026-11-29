package p2pchat.gui;

import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import javax.swing.BorderFactory;
import javax.swing.JTextField;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

// A rounded dark text field with a grey hint while empty, an accent ring while focused and a red ring on error.
final class HintTextField extends JTextField {
    private final String hint;
    private boolean error;

    HintTextField(String hint, int columns) {
        super(columns);
        this.hint = hint;
        setOpaque(false);
        setFont(Theme.font(java.awt.Font.PLAIN, 14f));
        setForeground(Theme.TEXT);
        setCaretColor(Theme.TEXT);
        setSelectionColor(new java.awt.Color(0x3A6FD1));
        setSelectedTextColor(java.awt.Color.WHITE);
        setBorder(BorderFactory.createEmptyBorder(9, 13, 9, 13));
        addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { repaint(); }
            @Override public void focusLost(FocusEvent e) { repaint(); }
        });
    }

    void setError(boolean error) {
        if (this.error != error) {
            this.error = error;
            repaint();
        }
    }

    // Typing or pasting more than this many characters is cut off.
    void setMaxLength(int max) {
        ((AbstractDocument) getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass fb, int offset, String text, AttributeSet attrs) throws BadLocationException {
                replace(fb, offset, 0, text, attrs);
            }

            @Override
            public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs) throws BadLocationException {
                if (text == null) {
                    super.replace(fb, offset, length, text, attrs);
                    return;
                }
                int room = max - (fb.getDocument().getLength() - length);
                if (room <= 0) {
                    return;
                }
                super.replace(fb, offset, length, text.length() > room ? text.substring(0, room) : text, attrs);
            }
        });
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.antialias(g2);
        g2.setColor(Theme.PANEL_ALT);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
        g2.setColor(error ? Theme.DANGER : isFocusOwner() ? Theme.ACCENT : Theme.BORDER);
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
        g2.dispose();

        super.paintComponent(g);

        if (getText().isEmpty() && hint != null) {
            Graphics2D h = (Graphics2D) g.create();
            Theme.antialias(h);
            h.setFont(getFont());
            h.setColor(Theme.MUTED);
            Insets in = getInsets();
            FontMetrics fm = h.getFontMetrics();
            int y = in.top + (getHeight() - in.top - in.bottom - fm.getHeight()) / 2 + fm.getAscent();
            h.drawString(hint, in.left, y);
            h.dispose();
        }
    }
}
