package p2pchat.gui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.ScrollPaneConstants;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.text.JTextComponent;

// Colors, fonts and small helpers shared by all GUI classes. Dark and minimal.
final class Theme {
    static final Color BG = new Color(0x0B0C0F);
    static final Color LOGIN_BG = new Color(0x050506);
    static final Color PANEL = new Color(0x15171C);
    static final Color PANEL_ALT = new Color(0x1E2128);
    static final Color PANEL_HOVER = new Color(0x2A2E38);
    static final Color BORDER = new Color(0x2C303A);

    static final Color TEXT = new Color(0xE8EAF0);
    static final Color MUTED = new Color(0x8B909C);
    static final Color DISABLED = new Color(0x5A5E69);

    static final Color ACCENT = new Color(0x4C8DFF);
    static final Color ACCENT_HOVER = new Color(0x6BA1FF);
    static final Color ACCENT_PRESSED = new Color(0x3A74D8);

    static final Color OWN_BUBBLE = new Color(0x2B57AD);
    static final Color OWN_NAME = new Color(0xCADBFF);
    static final Color OWN_TIME = new Color(0xA9C2F0);
    static final Color PEER_BUBBLE = new Color(0x262A34);
    static final Color PEER_NAME = new Color(0x8FB8FF);

    static final Color DANGER = new Color(0xFF7B72);
    static final Color DANGER_BG = new Color(0x3A1D21);
    static final Color DANGER_BG_HOVER = new Color(0x4D262B);
    static final Color OK = new Color(0x3FB950);
    static final Color WARN = new Color(0xD9A441);
    static final Color IDLE = new Color(0x6B7080);

    static final int ARC = 18;

    private static final String FAMILY = pickFamily();

    private Theme() {}

    private static String pickFamily() {
        String[] wanted = {"Segoe UI", "Inter", "SF Pro Text", "Helvetica Neue", "Noto Sans", "Ubuntu", "Roboto", "Arial"};
        Set<String> have = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String family : wanted) {
            if (have.contains(family)) {
                return family;
            }
        }
        return Font.SANS_SERIF;
    }

    static Font font(int style, float size) {
        return new Font(FAMILY, style, 1).deriveFont(style, size);
    }

    static void antialias(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    // Tooltips are the only default-looking widgets left; make them match.
    static void installDefaults() {
        UIManager.put("ToolTip.background", PANEL_HOVER);
        UIManager.put("ToolTip.foreground", TEXT);
        UIManager.put("ToolTip.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER), BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        UIManager.put("ToolTip.font", font(Font.PLAIN, 12f));
    }

    static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // Text for a JLabel that wraps at the given width. (Swing's HTML only takes the width of a table into
    // account when it computes the preferred size of a label; a CSS width on a div is ignored there.)
    static String wrapped(String text, int widthPx) {
        return "<html><table width='" + widthPx + "' cellpadding='0' cellspacing='0'><tr><td>"
                + escape(text) + "</td></tr></table></html>";
    }

    static String wrappedCentered(String text, int widthPx) {
        return "<html><table width='" + widthPx + "' cellpadding='0' cellspacing='0'><tr><td align='center'>"
                + escape(text) + "</td></tr></table></html>";
    }

    // Runs the task after every change of the text.
    static void onChange(JTextComponent component, Runnable task) {
        component.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { task.run(); }
            @Override public void removeUpdate(DocumentEvent e) { task.run(); }
            @Override public void changedUpdate(DocumentEvent e) { task.run(); }
        });
    }

    // Thin dark scroll bar, transparent background, no arrows.
    static void styleScroll(JScrollPane pane) {
        pane.setBorder(null);
        pane.setViewportBorder(null);
        pane.setOpaque(false);
        pane.getViewport().setOpaque(false);
        pane.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        pane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        pane.getVerticalScrollBar().setUI(new ThinScrollBarUI());
        pane.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
        pane.getVerticalScrollBar().setOpaque(false);
        pane.getVerticalScrollBar().setUnitIncrement(18);
    }

    private static final class ThinScrollBarUI extends BasicScrollBarUI {
        @Override
        protected JButton createDecreaseButton(int orientation) {
            return nothing();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return nothing();
        }

        private static JButton nothing() {
            JButton b = new JButton();
            Dimension zero = new Dimension(0, 0);
            b.setPreferredSize(zero);
            b.setMinimumSize(zero);
            b.setMaximumSize(zero);
            return b;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
            // transparent
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            antialias(g2);
            g2.setColor(isThumbRollover() || isDragging ? new Color(0x5A606E) : new Color(0x3A3F4A));
            g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 6, 6);
            g2.dispose();
        }
    }
}
