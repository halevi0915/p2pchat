package p2pchat.gui;

import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.GraphicsDevice;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.KeyStroke;

// The one window: shows the login page first, then the chat scene. F11 toggles fullscreen.
final class AppFrame extends JFrame {
    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);
    private final LoginPanel login;
    private ChatScene scene;

    private boolean fullscreen;
    private Rectangle windowedBounds;

    AppFrame(String presetName) {
        super("P2P Chat");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                quit();
            }
        });
        setMinimumSize(new Dimension(900, 580));
        setSize(1120, 720);
        setLocationRelativeTo(null);

        login = new LoginPanel(presetName, this::enterChat);
        root.setBackground(Theme.BG);
        root.add(login, "login");
        setContentPane(root);

        JComponent keys = getRootPane();
        keys.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0), "fullscreen");
        keys.getActionMap().put("fullscreen", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { toggleFullscreen(); }
        });
        keys.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "leaveFullscreen");
        keys.getActionMap().put("leaveFullscreen", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                if (fullscreen) {
                    toggleFullscreen();
                }
            }
        });
    }

    void focusLogin() {
        login.focusField();
    }

    private void enterChat(String username) {
        scene = new ChatScene(username, Path.of("."), this::quit);
        root.add(scene, "chat");
        cards.show(root, "chat");
        setTitle("P2P Chat - " + username);
        root.revalidate();
        root.repaint();
    }

    // Closes a running connection politely, then ends the program. Used by the Quit button and the window's X.
    void quit() {
        if (scene != null) {
            scene.shutdown();
        }
        dispose();
        System.exit(0);
    }

    private void toggleFullscreen() {
        GraphicsDevice device = getGraphicsConfiguration().getDevice();
        if (!fullscreen) {
            windowedBounds = getBounds();
            dispose();                      // a window must not be displayable to change its decoration
            setUndecorated(true);
            setVisible(true);
            if (device.isFullScreenSupported()) {
                device.setFullScreenWindow(this);
            } else {
                setBounds(getGraphicsConfiguration().getBounds());
            }
            fullscreen = true;
        } else {
            if (device.getFullScreenWindow() == this) {
                device.setFullScreenWindow(null);
            }
            dispose();
            setUndecorated(false);
            setVisible(true);
            if (windowedBounds != null) {
                setBounds(windowedBounds);
            }
            fullscreen = false;
        }
        root.requestFocusInWindow();
    }
}
