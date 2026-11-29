package p2pchat.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import p2pchat.network.ConnectionState;

/**
 * The panel at the top: who you are, what the connection is doing, and a second line with details.
 * That second line also shows short notices for a few seconds, then returns to the details.
 */
final class StatusBar extends RoundedPanel implements Notifier {
    private static final int INFO_MS = 5000;
    private static final int ERROR_MS = 9000;

    private final JLabel dot = new JLabel("\u25cf");
    private final JLabel stateLabel = new JLabel(Texts.stateTitle(ConnectionState.DISCONNECTED));
    private final JLabel detailLabel = new JLabel(" ", SwingConstants.CENTER);
    private final Timer noticeTimer = new Timer(INFO_MS, e -> showDetail());
    private String detail = " ";

    StatusBar(String username) {
        super(new BorderLayout(16, 0), Theme.PANEL, Theme.ARC);
        setBorder(new EmptyBorder(10, 18, 10, 18));
        noticeTimer.setRepeats(false);

        JLabel small = new JLabel("Logged in as");
        small.setFont(Theme.font(Font.PLAIN, 11f));
        small.setForeground(Theme.MUTED);
        JLabel user = new JLabel(username);
        user.setFont(Theme.font(Font.BOLD, 14f));
        user.setForeground(Theme.TEXT);
        JPanel west = new JPanel(new GridLayout(2, 1));
        west.setOpaque(false);
        west.add(small);
        west.add(user);

        dot.setFont(Theme.font(Font.PLAIN, 14f));
        stateLabel.setFont(Theme.font(Font.BOLD, 14f));
        stateLabel.setForeground(Theme.TEXT);
        JPanel stateRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
        stateRow.setOpaque(false);
        stateRow.add(dot);
        stateRow.add(stateLabel);
        detailLabel.setFont(Theme.font(Font.PLAIN, 12f));
        detailLabel.setForeground(Theme.MUTED);
        JPanel center = new JPanel(new GridLayout(2, 1, 0, 2));
        center.setOpaque(false);
        center.add(stateRow);
        center.add(detailLabel);

        JLabel hint = new JLabel("F11 \u00b7 fullscreen");
        hint.setFont(Theme.font(Font.PLAIN, 11f));
        hint.setForeground(Theme.DISABLED);
        JPanel east = new JPanel(new GridBagLayout());
        east.setOpaque(false);
        east.add(hint);

        add(west, BorderLayout.WEST);
        add(center, BorderLayout.CENTER);
        add(east, BorderLayout.EAST);
        setState(ConnectionState.DISCONNECTED, Texts.statusDetail(ConnectionState.DISCONNECTED, null, null));
    }

    // Updates the state line and the detail line (a running notice is not interrupted).
    void setState(ConnectionState state, String detailText) {
        dot.setForeground(switch (state) {
            case DISCONNECTED -> Theme.IDLE;
            case LISTENING, CONNECTING -> Theme.WARN;
            case CONNECTED -> Theme.OK;
        });
        stateLabel.setText(Texts.stateTitle(state));
        detail = detailText;
        if (!noticeTimer.isRunning()) {
            showDetail();
        }
    }

    @Override
    public void info(String text) {
        notice(text, false);
    }

    @Override
    public void error(String text) {
        notice(text, true);
    }

    private void notice(String text, boolean error) {
        detailLabel.setForeground(error ? Theme.DANGER : Theme.TEXT);
        detailLabel.setText(text);
        detailLabel.setToolTipText(text);
        noticeTimer.setInitialDelay(error ? ERROR_MS : INFO_MS);
        noticeTimer.restart();
    }

    private void showDetail() {
        detailLabel.setForeground(Theme.MUTED);
        detailLabel.setText(detail);
        detailLabel.setToolTipText(null);
    }
}
