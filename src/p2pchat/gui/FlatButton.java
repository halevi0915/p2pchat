package p2pchat.gui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import javax.swing.JButton;

// A flat rounded button. It paints itself, so it looks the same on every look and feel.
final class FlatButton extends JButton {
    enum Kind { PRIMARY, SECONDARY, DANGER, GHOST }

    private static final int RADIUS = 12;
    private final Kind kind;

    FlatButton(String text, Kind kind) {
        super(text);
        this.kind = kind;
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setMargin(new Insets(0, 0, 0, 0));
        setRolloverEnabled(true);
        setFocusable(false);      // the text fields keep the focus; Enter in them does the same job
        setFont(Theme.font(java.awt.Font.BOLD, 13f));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    @Override
    public Dimension getPreferredSize() {
        if (isPreferredSizeSet()) {
            return super.getPreferredSize();
        }
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(getText()) + 28, Math.max(34, fm.getHeight() + 14));
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();      // never squeezed below its natural size by a layout manager
    }

    private Color background() {
        boolean pressed = getModel().isPressed();
        boolean hover = getModel().isRollover();
        if (!isEnabled()) {
            return kind == Kind.GHOST ? null : Theme.PANEL_ALT;
        }
        return switch (kind) {
            case PRIMARY -> pressed ? Theme.ACCENT_PRESSED : hover ? Theme.ACCENT_HOVER : Theme.ACCENT;
            case SECONDARY -> pressed || hover ? Theme.PANEL_HOVER : Theme.PANEL_ALT;
            case DANGER -> pressed || hover ? Theme.DANGER_BG_HOVER : Theme.DANGER_BG;
            case GHOST -> hover || pressed ? Theme.PANEL_HOVER : null;
        };
    }

    private Color textColor() {
        if (!isEnabled()) {
            return Theme.DISABLED;
        }
        return switch (kind) {
            case PRIMARY -> Color.WHITE;
            case SECONDARY -> Theme.TEXT;
            case DANGER -> Theme.DANGER;
            case GHOST -> getModel().isRollover() ? Theme.TEXT : Theme.MUTED;
        };
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.antialias(g2);
        Color bg = background();
        if (bg != null) {
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), RADIUS, RADIUS);
        }
        g2.setFont(getFont());
        FontMetrics fm = g2.getFontMetrics();
        int x = (getWidth() - fm.stringWidth(getText())) / 2;
        int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
        g2.setColor(textColor());
        g2.drawString(getText(), x, y);
        g2.dispose();
    }
}
