package p2pchat.gui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import p2pchat.model.Contact;

/**
 * The left panel: contact cards (click to join, x to delete), a small hint while the list is empty,
 * an "add contact" form that replaces the list while it is open, and the Quit button at the bottom.
 */
final class ContactsPanel extends RoundedPanel {
    private static final String LIST = "list", EMPTY = "empty", FORM = "form";

    private final ContactBook book;
    private final Consumer<Contact> onJoin;
    private final Notifier notifier;
    private final Runnable onChanged;

    private final CardLayout cards = new CardLayout();
    private final JPanel body = new JPanel(cards);
    private final ListPanel list = new ListPanel();
    private final FlatButton addButton = new FlatButton("+ Add", FlatButton.Kind.SECONDARY);

    private final HintTextField nameField = new HintTextField("Name", 12);
    private final HintTextField hostField = new HintTextField("IP address or host name", 12);
    private final HintTextField portField = new HintTextField("Port", 12);
    private final JLabel formError = new JLabel(" ");
    private boolean formOpen;

    /**
     * @param onJoin    called when a card is clicked
     * @param onChanged called after a contact was added or removed
     * @param onQuit    called by the Quit button
     */
    ContactsPanel(ContactBook book, Consumer<Contact> onJoin, Notifier notifier, Runnable onChanged, Runnable onQuit) {
        super(new BorderLayout(0, 12), Theme.PANEL, Theme.ARC);
        this.book = book;
        this.onJoin = onJoin;
        this.notifier = notifier;
        this.onChanged = onChanged;
        setBorder(new EmptyBorder(14, 14, 14, 14));
        setPreferredSize(new Dimension(290, 0));

        JLabel title = new JLabel("Contacts");
        title.setFont(Theme.font(Font.BOLD, 16f));
        title.setForeground(Theme.TEXT);
        addButton.setPreferredSize(new Dimension(70, 32));
        addButton.setToolTipText("Add a contact");
        addButton.addActionListener(e -> showAddForm("", "", ""));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(title, BorderLayout.WEST);
        header.add(addButton, BorderLayout.EAST);

        JScrollPane scroll = new JScrollPane(list);
        Theme.styleScroll(scroll);
        body.setOpaque(false);
        body.add(scroll, LIST);
        body.add(buildEmpty(), EMPTY);
        body.add(buildForm(), FORM);

        FlatButton quit = new FlatButton("Quit", FlatButton.Kind.DANGER);
        quit.setPreferredSize(new Dimension(100, 36));
        quit.addActionListener(e -> onQuit.run());

        add(header, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        add(quit, BorderLayout.SOUTH);
        refresh();
    }

    // Opens the form with these values already filled in (empty strings for a blank form).
    void showAddForm(String name, String host, String port) {
        nameField.setText(name);
        hostField.setText(host);
        portField.setText(port);
        setFormError(null);
        formOpen = true;
        addButton.setEnabled(false);
        cards.show(body, FORM);
        SwingUtilities.invokeLater(() -> (name.isEmpty() ? nameField : portField.getText().isEmpty() ? portField : nameField).requestFocusInWindow());
    }

    // Rebuilds the cards from the contact book.
    void refresh() {
        list.removeAll();
        for (Contact c : book.getAll()) {
            list.add(new ContactCard(c));
            Component gap = Box.createVerticalStrut(8);
            ((JComponent) gap).setAlignmentX(Component.LEFT_ALIGNMENT);
            list.add(gap);
        }
        list.revalidate();
        list.repaint();
        if (!formOpen) {
            cards.show(body, book.isEmpty() ? EMPTY : LIST);
        }
    }

    // ------------------------------------------------------------------ actions

    private void delete(Contact c) {
        try {
            book.remove(c.getName());
            notifier.info("Removed contact " + c.getName() + ".");
        } catch (InputException e) {
            notifier.error(e.getMessage());
        }
        refresh();
        onChanged.run();
    }

    private void submitForm() {
        try {
            Contact c = book.add(nameField.getText(), hostField.getText(), portField.getText());
            closeForm();
            notifier.info("Saved contact " + c.getName() + ".");
            onChanged.run();
        } catch (InputException e) {
            setFormError(e.getMessage());
        }
    }

    private void closeForm() {
        formOpen = false;
        addButton.setEnabled(true);
        refresh();
    }

    private void setFormError(String text) {
        formError.setText(text == null ? " " : Theme.wrapped(text, 215));
        formError.setPreferredSize(null);
    }

    // ------------------------------------------------------------------ pages

    private JPanel buildEmpty() {
        JLabel title = new JLabel("No contacts yet", SwingConstants.CENTER);
        title.setFont(Theme.font(Font.BOLD, 14f));
        title.setForeground(Theme.TEXT);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel text = new JLabel(Theme.wrappedCentered("Add the people you chat with, then join them with a single click.", 200));
        text.setFont(Theme.font(Font.PLAIN, 12f));
        text.setForeground(Theme.MUTED);
        text.setAlignmentX(Component.CENTER_ALIGNMENT);
        FlatButton add = new FlatButton("+ Add contact", FlatButton.Kind.PRIMARY);
        add.setAlignmentX(Component.CENTER_ALIGNMENT);
        add.addActionListener(e -> showAddForm("", "", ""));

        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.add(title);
        column.add(Box.createVerticalStrut(6));
        column.add(text);
        column.add(Box.createVerticalStrut(14));
        column.add(add);

        JPanel page = new JPanel(new GridBagLayout());
        page.setOpaque(false);
        page.add(column);
        return page;
    }

    private JPanel buildForm() {
        JLabel title = new JLabel("New contact");
        title.setFont(Theme.font(Font.BOLD, 14f));
        title.setForeground(Theme.TEXT);
        formError.setFont(Theme.font(Font.PLAIN, 12f));
        formError.setForeground(Theme.DANGER);
        formError.setVerticalAlignment(SwingConstants.TOP);

        nameField.addActionListener(e -> hostField.requestFocusInWindow());
        hostField.addActionListener(e -> portField.requestFocusInWindow());
        portField.addActionListener(e -> submitForm());
        for (HintTextField f : new HintTextField[]{nameField, hostField, portField}) {
            Theme.onChange(f, () -> setFormError(null));
        }

        FlatButton cancel = new FlatButton("Cancel", FlatButton.Kind.SECONDARY);
        FlatButton save = new FlatButton("Save", FlatButton.Kind.PRIMARY);
        cancel.addActionListener(e -> closeForm());
        save.addActionListener(e -> submitForm());
        JPanel buttons = new JPanel(new GridLayout(1, 2, 8, 0));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(save);

        JPanel page = new JPanel(new GridBagLayout());
        page.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 8, 0);
        page.add(title, c);
        page.add(nameField, c);
        page.add(hostField, c);
        page.add(portField, c);
        c.insets = new Insets(0, 2, 4, 0);
        c.ipady = 22;
        page.add(formError, c);
        c.ipady = 0;
        c.insets = new Insets(0, 0, 0, 0);
        page.add(buttons, c);
        c.weighty = 1;
        c.fill = GridBagConstraints.BOTH;
        JPanel filler = new JPanel();
        filler.setOpaque(false);
        page.add(filler, c);
        return page;
    }

    // ------------------------------------------------------------------ list and cards

    private static final class ListPanel extends JPanel implements Scrollable {
        ListPanel() {
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int orientation, int direction) { return Math.max(40, r.height - 40); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private final class ContactCard extends RoundedPanel {
        ContactCard(Contact c) {
            super(new BorderLayout(8, 0), Theme.PANEL_ALT, 14);
            setBorder(new EmptyBorder(10, 14, 10, 8));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText("Click to connect to " + c.getName());

            JLabel name = new JLabel(c.getName());
            name.setFont(Theme.font(Font.BOLD, 14f));
            name.setForeground(Theme.TEXT);
            JLabel address = new JLabel(c.getHost() + ":" + c.getPort());
            address.setFont(Theme.font(Font.PLAIN, 12f));
            address.setForeground(Theme.MUTED);
            JPanel texts = new JPanel(new GridLayout(2, 1, 0, 1));
            texts.setOpaque(false);
            texts.add(name);
            texts.add(address);

            FlatButton delete = new FlatButton("\u00d7", FlatButton.Kind.GHOST);
            delete.setFont(Theme.font(Font.PLAIN, 18f));
            delete.setPreferredSize(new Dimension(30, 30));
            delete.setToolTipText("Delete " + c.getName());
            delete.addActionListener(e -> delete(c));
            JPanel east = new JPanel(new GridBagLayout());
            east.setOpaque(false);
            east.add(delete);

            add(texts, BorderLayout.CENTER);
            add(east, BorderLayout.EAST);

            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { setFill(Theme.PANEL_HOVER); }

                @Override public void mouseExited(MouseEvent e) {
                    if (!contains(e.getPoint())) {      // still inside when the pointer only moved onto the x button
                        setFill(Theme.PANEL_ALT);
                    }
                }

                @Override public void mouseReleased(MouseEvent e) {
                    if (SwingUtilities.isLeftMouseButton(e) && contains(e.getPoint())) {
                        onJoin.accept(c);
                    }
                }
            });
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }
    }
}
