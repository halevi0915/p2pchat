package p2pchat.gui;

import javax.swing.SwingUtilities;

/**
 * Entry point of the graphical version.
 * Optional argument: a username to pre-fill on the login page, handy when starting two instances.
 */
public final class GuiMain {
    public static final String VERSION = "1.0";
    public static final String AUTHOR = "Haszon Levente";

    private GuiMain() {}

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        String preset = args.length > 0 ? args[0] : null;

        SwingUtilities.invokeLater(() -> {
            Theme.installDefaults();
            AppFrame frame = new AppFrame(preset);
            frame.setVisible(true);
            frame.focusLogin();
        });
    }
}
