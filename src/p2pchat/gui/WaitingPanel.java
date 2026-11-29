package p2pchat.gui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagLayout;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

// Shown in the main panel while waiting for a peer or while connecting. Has a Cancel button.
final class WaitingPanel extends JPanel {
    private final JLabel title = new JLabel(" ", SwingConstants.CENTER);
    private final JLabel subtitle = new JLabel(" ", SwingConstants.CENTER);

    WaitingPanel(Runnable onCancel) {
        super(new GridBagLayout());
        setOpaque(false);

        Spinner spinner = new Spinner();
        spinner.setAlignmentX(Component.CENTER_ALIGNMENT);
        title.setFont(Theme.font(Font.BOLD, 20f));
        title.setForeground(Theme.TEXT);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        subtitle.setFont(Theme.font(Font.PLAIN, 13f));
        subtitle.setForeground(Theme.MUTED);
        subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        FlatButton cancel = new FlatButton("Cancel", FlatButton.Kind.SECONDARY);
        cancel.setPreferredSize(new Dimension(110, 36));
        cancel.setAlignmentX(Component.CENTER_ALIGNMENT);
        cancel.addActionListener(e -> onCancel.run());

        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.add(spinner);
        column.add(Box.createVerticalStrut(16));
        column.add(title);
        column.add(Box.createVerticalStrut(6));
        column.add(subtitle);
        column.add(Box.createVerticalStrut(22));
        column.add(cancel);
        add(column);
    }

    void show(String titleText, String subtitleText) {
        title.setText(titleText);
        subtitle.setText(Theme.wrappedCentered(subtitleText, 360));
    }
}
