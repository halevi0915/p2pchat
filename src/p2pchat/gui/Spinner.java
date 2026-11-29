package p2pchat.gui;

import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.HierarchyEvent;
import javax.swing.JComponent;
import javax.swing.Timer;

// A small turning arc for "please wait". It only runs while it is actually on screen.
final class Spinner extends JComponent {
    private int angle;
    private final Timer timer = new Timer(40, e -> {
        angle = (angle + 14) % 360;
        repaint();
    });

    Spinner() {
        setOpaque(false);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                if (isShowing()) {
                    timer.start();
                } else {
                    timer.stop();
                }
            }
        });
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(40, 40);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.antialias(g2);
        int size = Math.min(getWidth(), getHeight()) - 6;
        int x = (getWidth() - size) / 2;
        int y = (getHeight() - size) / 2;
        g2.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(Theme.PANEL_HOVER);
        g2.drawOval(x, y, size, size);
        g2.setColor(Theme.ACCENT);
        g2.drawArc(x, y, size, size, -angle, 100);
        g2.dispose();
    }
}
