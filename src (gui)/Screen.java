import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/** A parchment board with a title, a form, and room for an error beside the buttons. */
@SuppressWarnings("serial")
abstract class Screen extends JPanel {
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    final BursaGui game;
    /** Receives the keyboard when the screen opens. */
    JComponent first;
    private final JPanel board = Theme.framed(Theme.PARCHMENT, new BorderLayout(0, 10), 18);
    private final Theme.Column form = new Theme.Column(new GridBagLayout());
    private final JScrollPane formScroll = Theme.scroll(form);
    private final JPanel footer = Theme.clear(new BorderLayout(12, 0));
    private final JTextArea error = Theme.text("", 20, Theme.RED);
    private JButton submit;
    private boolean tall;

    Screen(BursaGui game, Place place) {
        super(null);
        this.game = game;
        setOpaque(false);
        JPanel header = Theme.clear(new BorderLayout(14, 0));
        header.add(new JLabel(Sprites.icon(place.icon, 3)), BorderLayout.WEST);
        JPanel words = Theme.clear(new GridLayout(2, 1));
        words.add(Theme.label(place.title, 34, Theme.TURNIP));
        words.add(Theme.label(place.hint, 20, Theme.MUTED));
        header.add(words, BorderLayout.CENTER);
        error.setName("error");
        footer.add(error, BorderLayout.CENTER);
        board.add(header, BorderLayout.NORTH);
        board.add(formScroll, BorderLayout.CENTER);
        board.add(footer, BorderLayout.SOUTH);
        add(board);
    }

    /** Puts a list beside the form, the main button under the form, and lets the board use the full height. */
    void listBeside(JComponent list) {
        tall = true;
        footer.setVisible(false);
        if (submit != null) put(0, 98, 2, null, submit);
        GridBagConstraints filler = new GridBagConstraints(); // Keeps the form at the top of a taller board.
        filler.gridy = 99;
        filler.weighty = 1;
        form.add(Theme.clear(null), filler);
        formScroll.setPreferredSize(new Dimension(334, 100));
        form.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));
        JPanel split = Theme.clear(new BorderLayout(18, 0));
        split.add(formScroll, BorderLayout.WEST);
        split.add(list, BorderLayout.CENTER);
        board.add(split, BorderLayout.CENTER);
    }

    @Override public void doLayout() {
        int width = Math.min(getWidth() - 32, 1000);
        int height = Math.min(getHeight() - 12, tall ? 620 : board.getPreferredSize().height);
        board.setBounds((getWidth() - width) / 2, (getHeight() - height) / 2, width, height);
    }

    @Override public void addNotify() {
        super.addNotify();
        getRootPane().setDefaultButton(submit);
    }

    /** Adds a labelled control at a grid position; span 2 uses the full width. */
    void put(int column, int row, int span, String label, JComponent control) {
        JPanel cell = new JPanel(new BorderLayout(0, 2)) {
            @Override public Dimension getMinimumSize() { return getPreferredSize(); } // Long text must not squash the rows.
        };
        cell.setOpaque(false);
        if (label != null) {
            JLabel caption = Theme.label(label, 20, Theme.INK);
            caption.setLabelFor(control);
            cell.add(caption, BorderLayout.NORTH);
        }
        cell.add(control, BorderLayout.CENTER);
        if (span == 1) cell.setPreferredSize(new Dimension(10, cell.getPreferredSize().height)); // Equal columns.
        GridBagConstraints at = new GridBagConstraints();
        at.gridx = column;
        at.gridy = row;
        at.gridwidth = span;
        at.weightx = 1;
        at.fill = GridBagConstraints.HORIZONTAL;
        at.insets = new Insets(0, column == 0 ? 0 : 9, 10, column == 0 && span == 1 ? 9 : 0);
        form.add(cell, at);
    }

    /** The main button, also pressed by Enter. */
    void submit(String text, Place next, BursaGui.Deed deed) {
        submit = new Theme.Button("submit", text, Theme.LEAF, () -> game.act(this, next, deed));
        footer.add(submit, BorderLayout.EAST);
    }

    void fail(String message) {
        error.setText(message);
        if (tall) footer.setVisible(!message.isEmpty());
        revalidate();
    }

    JComboBox<Wallet> pouches(String name, Wallet chosen) {
        JComboBox<Wallet> combo = Theme.combo(name, game.ledger().getWallets(),
                w -> w.getName() + "  (" + Theme.peso(w.getBalance()) + ")");
        combo.setSelectedItem(chosen);
        return combo;
    }

    /** The shared "which pouch" box. The choice carries over to the other screens. */
    JComboBox<Wallet> pouch(boolean reopen) {
        JComboBox<Wallet> combo = pouches("pouch", game.selected());
        combo.addActionListener(e -> {
            game.select((Wallet) combo.getSelectedItem());
            if (reopen) game.reopen();
        });
        return combo;
    }

    static BigDecimal amount(JTextField field) { return Money.parse(field.getText().trim()); }

    /** Same rule as the console: blank or today means now, and a past day is stamped at 12:00 local time. */
    Instant when(JTextField field) {
        String text = field.getText().trim();
        if (text.isEmpty()) return Instant.now();
        try {
            LocalDate date = LocalDate.parse(Main.unsigned(text));
            return date.equals(LocalDate.now(game.ledger().getZone())) ? Instant.now()
                    : date.atTime(12, 0).atZone(game.ledger().getZone()).toInstant();
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Use the YYYY-MM-DD format for the date, for example 2026-11-28.");
        }
    }

    /** Arrows around a month name. The month carries over between Rations and Harvest. */
    JPanel monthPicker(boolean reopen) {
        JLabel name = Theme.centered(Theme.label(MONTH.format(game.month()), 24, Theme.INK));
        JPanel picker = Theme.clear(new BorderLayout(6, 0));
        picker.add(monthButton("previous-month", "<", "Previous month", -1, name, reopen), BorderLayout.WEST);
        picker.add(name, BorderLayout.CENTER);
        picker.add(monthButton("next-month", ">", "Next month", 1, name, reopen), BorderLayout.EAST);
        return picker;
    }

    private JButton monthButton(String id, String sign, String words, int step, JLabel name, boolean reopen) {
        JButton button = new Theme.Button(id, sign, Theme.WOOD, () -> {
            game.shiftMonth(step);
            name.setText(MONTH.format(game.month()));
            if (reopen) game.reopen();
        });
        button.getAccessibleContext().setAccessibleName(words);
        return button;
    }

    static JPanel choices(Theme.Choice... choices) {
        ButtonGroup group = new ButtonGroup();
        JPanel row = Theme.clear(new GridLayout(1, 0, 8, 0));
        for (Theme.Choice choice : choices) {
            group.add(choice);
            row.add(choice);
        }
        choices[0].setSelected(true);
        return row;
    }

    /** A scrolling list of rows, or one friendly line when there are none. */
    static JPanel list(String title, String empty, List<? extends Component> rows) {
        Theme.Column column = new Theme.Column(null);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        for (Component row : rows) {
            JPanel spaced = Theme.clear(new BorderLayout());
            spaced.setBorder(BorderFactory.createEmptyBorder(0, 0, 14, 10));
            spaced.add(row);
            spaced.setMaximumSize(new Dimension(Integer.MAX_VALUE, spaced.getPreferredSize().height));
            column.add(spaced);
        }
        if (rows.isEmpty()) column.add(Theme.text(empty, 22, Theme.MUTED));
        return titled(title, Theme.scroll(column));
    }

    static JPanel titled(String title, JComponent content) {
        JPanel panel = Theme.framed(Theme.FIELD, new BorderLayout(0, 8), 14);
        panel.add(Theme.label(title, 24, Theme.LEAF), BorderLayout.NORTH);
        panel.add(content, BorderLayout.CENTER);
        return panel;
    }

    static double share(BigDecimal part, BigDecimal whole) {
        return whole.signum() == 0 ? 0 : part.doubleValue() / whole.doubleValue();
    }
}
