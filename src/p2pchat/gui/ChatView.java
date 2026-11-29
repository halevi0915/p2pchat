package p2pchat.gui;

import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import p2pchat.model.Message;

/**
 * The messenger-style history: own messages as blue bubbles on the right, the peer's as grey bubbles
 * on the left, each with name and time on top, and centered grey notices for connection events.
 *
 * The rows are laid out by hand because the height of a bubble depends on the available width
 * (text wrapping). Everything is rebuilt for the new width whenever the window is resized.
 */
final class ChatView extends JScrollPane {
    private static final int BUBBLE_ARC = 18;

    private final Content content;

    ChatView() {
        this(new Content());
    }

    private ChatView(Content content) {
        super(content, VERTICAL_SCROLLBAR_AS_NEEDED, HORIZONTAL_SCROLLBAR_NEVER);
        this.content = content;
        Theme.styleScroll(this);
    }

    void addMessage(Message message, boolean own) {
        append(new MessageRow(message, own), own);
    }

    void addNotice(String text) {
        append(new NoticeRow(text), false);
    }

    void clear() {
        content.clearRows();
        content.revalidate();
        content.repaint();
    }

    private void append(Row row, boolean forceScroll) {
        JScrollBar bar = getVerticalScrollBar();
        boolean wasAtBottom = bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - 48;
        content.addRow(row);
        content.revalidate();
        if (forceScroll || wasAtBottom) {
            SwingUtilities.invokeLater(() -> bar.setValue(bar.getMaximum()));
        }
    }

    // ------------------------------------------------------------------ rows

    // One line of the history. Knows its own height for a given width.
    private abstract static class Row extends JPanel {
        private int cachedWidth = -1;
        private int cachedHeight;

        Row() {
            super(null);
            setOpaque(false);
        }

        // Positions the children for this width and returns the height of the row.
        final int layoutFor(int width) {
            if (width != cachedWidth) {
                cachedHeight = computeLayout(width);
                cachedWidth = width;
            }
            return cachedHeight;
        }

        abstract int computeLayout(int width);
    }

    private static final class MessageRow extends Row {
        private static final int MARGIN = 10, PAD_X = 13, PAD_Y = 8, GAP = 3, ROW_GAP = 6;

        private final boolean own;
        private final JLabel nameLabel;
        private final JLabel timeLabel;
        private final JTextArea text;
        private final Rectangle bubble = new Rectangle();

        MessageRow(Message message, boolean own) {
            this.own = own;
            nameLabel = new JLabel(message.getSender());
            nameLabel.setFont(Theme.font(Font.BOLD, 12f));
            nameLabel.setForeground(own ? Theme.OWN_NAME : Theme.PEER_NAME);
            timeLabel = new JLabel(Texts.time(message.getTimestamp()), SwingConstants.RIGHT);
            timeLabel.setFont(Theme.font(Font.PLAIN, 11f));
            timeLabel.setForeground(own ? Theme.OWN_TIME : Theme.MUTED);

            text = new JTextArea(message.getText());
            text.setEditable(false);
            text.setLineWrap(true);
            text.setWrapStyleWord(true);
            text.setOpaque(false);
            text.setBorder(null);
            text.setFont(Theme.font(Font.PLAIN, 14f));
            text.setForeground(Theme.TEXT);
            text.setCaretColor(new Color(0, 0, 0, 0));          // read-only: no blinking caret, but selecting/copying works
            text.setSelectionColor(new Color(0x3A6FD1));

            add(nameLabel);
            add(timeLabel);
            add(text);
        }

        @Override
        int computeLayout(int width) {
            int maxBubble = Math.max(120, (int) ((width - 2 * MARGIN) * 0.72));
            maxBubble = Math.min(maxBubble, Math.max(60, width - 2 * MARGIN));
            int innerMax = Math.max(40, maxBubble - 2 * PAD_X);

            Dimension nameSize = nameLabel.getPreferredSize();
            Dimension timeSize = timeLabel.getPreferredSize();
            int metaWidth = nameSize.width + 12 + timeSize.width;

            // Width of the text as one line per paragraph; the bubble is no wider than that (or the name line).
            FontMetrics fm = text.getFontMetrics(text.getFont());
            int natural = 0;
            for (String line : text.getText().split("\n", -1)) {
                natural = Math.max(natural, fm.stringWidth(line));
            }
            int innerWidth = Math.min(innerMax, Math.max(natural + 6, metaWidth));

            text.setSize(innerWidth, Short.MAX_VALUE);
            int textHeight = Math.max(fm.getHeight(), text.getPreferredSize().height);
            int metaHeight = Math.max(nameSize.height, timeSize.height);

            int bubbleWidth = innerWidth + 2 * PAD_X;
            int bubbleHeight = PAD_Y + metaHeight + GAP + textHeight + PAD_Y;
            int bubbleX = own ? width - MARGIN - bubbleWidth : MARGIN;
            int bubbleY = ROW_GAP / 2;
            bubble.setBounds(bubbleX, bubbleY, bubbleWidth, bubbleHeight);

            int innerX = bubbleX + PAD_X;
            int metaY = bubbleY + PAD_Y;
            int nameWidth = Math.max(0, Math.min(nameSize.width, innerWidth - timeSize.width - 8));
            nameLabel.setBounds(innerX, metaY, nameWidth, metaHeight);
            timeLabel.setBounds(innerX + innerWidth - timeSize.width, metaY, timeSize.width, metaHeight);
            text.setBounds(innerX, metaY + metaHeight + GAP, innerWidth, textHeight);

            return bubbleHeight + ROW_GAP;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.antialias(g2);
            g2.setColor(own ? Theme.OWN_BUBBLE : Theme.PEER_BUBBLE);
            g2.fillRoundRect(bubble.x, bubble.y, bubble.width, bubble.height, BUBBLE_ARC, BUBBLE_ARC);
            g2.dispose();
        }
    }

    private static final class NoticeRow extends Row {
        private final JLabel label;
        private final Rectangle pill = new Rectangle();

        NoticeRow(String notice) {
            label = new JLabel(notice, SwingConstants.CENTER);
            label.setFont(Theme.font(Font.PLAIN, 12f));
            label.setForeground(Theme.MUTED);
            add(label);
        }

        @Override
        int computeLayout(int width) {
            Dimension d = label.getPreferredSize();
            int pillWidth = Math.max(40, Math.min(d.width + 26, width - 20));
            int pillHeight = d.height + 8;
            pill.setBounds((width - pillWidth) / 2, 6, pillWidth, pillHeight);
            label.setBounds(pill.x + 13, pill.y + 4, pillWidth - 26, d.height);
            return pillHeight + 12;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.antialias(g2);
            g2.setColor(Theme.PANEL_ALT);
            g2.fillRoundRect(pill.x, pill.y, pill.width, pill.height, pill.height, pill.height);
            g2.dispose();
        }
    }

    // ------------------------------------------------------------------ container

    // Stacks the rows top to bottom at the width of the viewport.
    private static final class Content extends JPanel implements Scrollable {
        private static final int PAD_TOP = 10, PAD_BOTTOM = 10;
        private final List<Row> rows = new ArrayList<>();

        Content() {
            super(null);
            setOpaque(false);
        }

        void addRow(Row row) {
            rows.add(row);
            add(row);
        }

        void clearRows() {
            rows.clear();
            removeAll();
        }

        private int availableWidth() {
            Container parent = getParent();
            int w = parent instanceof JViewport ? parent.getWidth() : getWidth();
            return Math.max(w, 200);
        }

        @Override
        public Dimension getPreferredSize() {
            int width = availableWidth();
            int height = PAD_TOP + PAD_BOTTOM;
            for (Row row : rows) {
                height += row.layoutFor(width);
            }
            return new Dimension(width, height);
        }

        @Override
        public void doLayout() {
            int width = getWidth();
            int y = PAD_TOP;
            for (Row row : rows) {
                int height = row.layoutFor(width);
                row.setBounds(0, y, width, height);
                y += height;
            }
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) { return Math.max(40, visible.height - 40); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
