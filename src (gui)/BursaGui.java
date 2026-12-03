import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.IntConsumer;
import java.util.prefs.Preferences;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.text.JTextComponent;

/**
 * Bursa as a small turnip farm. It shows and changes the same ledger as the console,
 * through the same {@link LedgerService} and {@link StorageManager}.
 */
@SuppressWarnings("serial")
public class BursaGui extends JPanel {
    /** What Sprout says after a change, and the sound that goes with it. */
    record News(Sound sound, String words) { }

    /** A change to the ledger. Returns the news, or null when the player cancelled. */
    interface Deed { News run() throws IOException; }

    private static final DateTimeFormatter TODAY = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH);
    private static final Preferences SETTINGS = Preferences.userRoot().node("bursa");

    private final StorageManager storage;
    private final IntConsumer exit;
    private final Scenery scenery = new Scenery();
    private final JPanel stage = Theme.clear(new BorderLayout());
    private final JLabel treasury = Theme.label("", 28, Theme.INK);
    private final JLabel pouches = Theme.label("", 22, Theme.INK);
    private final JLabel today = Theme.label("", 22, Theme.INK);
    private final JLabel saved = Theme.label("", 22, Theme.LEAF);
    private final JButton[] slots = new JButton[Place.values().length];
    private final Timer timer = new Timer(120, e -> beat());
    private final SproutBox sprout = new SproutBox(this);
    private LedgerService ledger;
    private Place place = Place.FARM;
    private UUID selected;
    private YearMonth month;
    private boolean dirty;
    private boolean moving = SETTINGS.getBoolean("animation", true);
    boolean loud = SETTINGS.getBoolean("sound", true);
    private int tick = 10;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                StorageManager storage = new StorageManager(Path.of(args.length == 0 ? "bursa.dat" : args[0]));
                show(new BursaGui(storage, code -> {
                    try { storage.close(); } catch (IOException ignored) { } // The lock ends with the process anyway.
                    System.exit(code);
                }));
            } catch (IOException | InvalidPathException e) {
                GameDialog.ask(null, "Storage error", e.getMessage(), null, "Close");
                System.exit(1);
            }
        });
    }

    private static void show(BursaGui game) {
        JFrame frame = new JFrame("Bursa");
        BufferedImage icon = new BufferedImage(66, 66, BufferedImage.TYPE_INT_ARGB);
        Sprites.draw(icon.getGraphics(), Sprites.get("sprout"), 3, 0, 3);
        frame.setIconImage(icon);
        frame.setContentPane(game);
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { game.leave(); }
        });
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        frame.setMinimumSize(new Dimension(Math.min(1040, screen.width), Math.min(700, screen.height)));
        frame.setSize(Math.min(1200, screen.width), Math.min(820, screen.height));
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        if (game.loud) Sound.wake();
    }

    BursaGui(StorageManager storage, IntConsumer exit) {
        super(new BorderLayout());
        this.storage = storage;
        this.exit = exit;
        boolean encrypted;
        try {
            encrypted = storage.fileIsEncrypted();
        } catch (IOException e) {
            encrypted = false; // Loading reports the same problem with a clear message.
        }
        add(new TitleScreen(this, encrypted));
        bind("ESCAPE", () -> walk(Place.FARM));
        for (Place target : Place.values()) bind(String.valueOf(target.ordinal() + 1), () -> walk(target));
        bind("0", this::rest);
        if (moving) timer.start();
    }

    /** Number keys pick a hotbar slot, except while the player types in a field. */
    private void bind(String key, Runnable action) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, new AbstractAction() {
            @Override public boolean isEnabled() {
                Component focus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
                return ledger != null && (key.equals("ESCAPE") || !(focus instanceof JTextComponent));
            }
            @Override public void actionPerformed(ActionEvent e) { action.run(); }
        });
    }

    StorageManager storage() { return storage; }
    LedgerService ledger() { return ledger; }
    Place place() { return place; }
    YearMonth month() { return month; }
    void shiftMonth(int months) { month = month.plusMonths(months); }
    int tick() { return tick; }
    boolean moving() { return moving; }

    void setMoving(boolean on) {
        moving = on;
        SETTINGS.putBoolean("animation", on);
        if (on) timer.start();
        else timer.stop();
    }

    void setLoud(boolean on) {
        loud = on;
        SETTINGS.putBoolean("sound", on);
        play(Sound.STEP);
    }

    void play(Sound sound) { if (loud) emit(sound); }

    /** Overridden by the tests, which must stay silent. */
    void emit(Sound sound) { sound.play(); }

    /** The pouch last chosen on any screen, or the first one. */
    Wallet selected() {
        List<Wallet> wallets = ledger.getWallets();
        return wallets.stream().filter(w -> w.getId().equals(selected)).findFirst().orElse(wallets.get(0));
    }

    void select(Wallet wallet) { selected = wallet.getId(); }

    /** Leaves the title screen with a loaded ledger. */
    void begin(LedgerService loaded) {
        ledger = loaded;
        month = YearMonth.now(ledger.getZone());
        removeAll();
        add(hud(), BorderLayout.NORTH);
        add(stage, BorderLayout.CENTER);
        JPanel bottom = Theme.clear(new BorderLayout(0, 6));
        bottom.setBorder(BorderFactory.createEmptyBorder(4, 12, 10, 12));
        bottom.add(sprout, BorderLayout.CENTER);
        bottom.add(hotbar(), BorderLayout.SOUTH);
        add(bottom, BorderLayout.SOUTH);
        open(Place.FARM);
        play(Sound.START);
        sprout.say(ledger.getWallets().isEmpty() ? "Welcome to the farm! Plant your first pouch to start keeping coins."
                : storage.hasPassword() ? "Welcome back! Every little coin has a place."
                : "Welcome back! Tip: protect this ledger with a password in the Toolshed.");
    }

    private JPanel hud() {
        treasury.setIcon(Sprites.icon("coin", 3));
        pouches.setIcon(Sprites.icon("satchel", 2));
        JPanel right = Theme.clear(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.add(chip(pouches));
        right.add(chip(today));
        right.add(chip(saved));
        JPanel hud = Theme.clear(new BorderLayout());
        hud.setBorder(BorderFactory.createEmptyBorder(10, 12, 2, 4));
        hud.add(chip(treasury), BorderLayout.WEST);
        hud.add(right, BorderLayout.EAST);
        return hud;
    }

    private static JPanel chip(JLabel label) {
        JPanel chip = Theme.framed(Theme.PARCHMENT, new BorderLayout(), 0);
        chip.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
        chip.add(label);
        chip.add(Box.createVerticalStrut(32), BorderLayout.EAST); // Same height with and without an icon.
        label.setIconTextGap(8);
        return chip;
    }

    private JPanel hotbar() {
        JPanel bar = Theme.clear(new GridLayout(1, 0, 6, 0));
        for (Place target : Place.values()) {
            JButton slot = slot(target.label, target.icon, target.ordinal() + 1, target.hint, () -> walk(target));
            slots[target.ordinal()] = slot;
            bar.add(slot);
        }
        bar.add(slot("Rest", "moon", 0, "Save and quit.", this::rest));
        return bar;
    }

    private static JButton slot(String label, String icon, int key, String hint, Runnable action) {
        JButton slot = new Theme.Button("slot-" + key, label, Theme.PARCHMENT, action) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                g.setFont(Theme.font(20));
                g.setColor(Theme.MUTED);
                Theme.crisp(g);
                g.drawString(String.valueOf(key), 12, 24);
            }
        };
        slot.setIcon(Sprites.icon(icon, 3));
        slot.setFont(Theme.font(20));
        slot.setIconTextGap(0);
        slot.setHorizontalTextPosition(SwingConstants.CENTER);
        slot.setVerticalTextPosition(SwingConstants.BOTTOM);
        slot.setBorder(BorderFactory.createEmptyBorder(7, 4, 8, 4));
        slot.setToolTipText(hint + " Key " + key + ".");
        return slot;
    }

    /** The player goes somewhere by hotbar, key, or plot. */
    void walk(Place next) {
        play(Sound.STEP);
        open(next);
    }

    /** Opens a fresh copy of a screen with the keyboard in its first field. */
    void open(Place next) {
        if (next.needsPouch() && ledger.getWallets().isEmpty()) {
            sprout.say("Plant a pouch first. Then " + next.label + " will have something to work with.");
            next = Place.NEW_POUCH;
        }
        place = next;
        JComponent screen = next.build(this);
        stage.removeAll();
        stage.add(screen);
        refresh();
        Component first = screen instanceof Screen board && board.first != null ? board.first
                : KeyboardFocusManager.getCurrentKeyboardFocusManager().getDefaultFocusTraversalPolicy().getFirstComponent(screen);
        if (first != null) SwingUtilities.invokeLater(first::requestFocusInWindow);
    }

    /** Rebuilds the current screen after a choice on it, keeping the keyboard on the same control. */
    void reopen() {
        Component focus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        String name = focus == null ? null : focus.getName();
        open(place);
        Component again = name == null ? null : find(stage, name);
        if (again != null) SwingUtilities.invokeLater(again::requestFocusInWindow);
    }

    private static Component find(Container parent, String name) {
        for (Component child : parent.getComponents()) {
            if (name.equals(child.getName())) return child;
            Component found = child instanceof Container container ? find(container, name) : null;
            if (found != null) return found;
        }
        return null;
    }

    /** Runs a change, saves it, and opens the next screen. A refused change stays on screen with its reason. */
    void act(Screen screen, Place next, Deed deed) {
        screen.fail("");
        long reached = questsReached();
        News news;
        try {
            news = deed.run();
        } catch (IllegalArgumentException | IOException e) {
            screen.fail(e.getMessage());
            play(Sound.BONK);
            return;
        }
        if (news == null) return;
        if (questsReached() > reached) news = new News(Sound.TRIUMPH, news.words() + " Quest reached!");
        dirty = true;
        try {
            save();
        } catch (IOException e) {
            news = new News(Sound.BONK, "Autosave failed: " + e.getMessage()
                    + " Your change is kept in memory. I will try again after your next one.");
        }
        open(next);
        play(news.sound());
        sprout.say(news.words());
    }

    private long questsReached() { return ledger.getWallets().stream().mapToLong(FarmScreen::questsReached).sum(); }

    private void save() throws IOException {
        storage.save(ledger);
        dirty = false;
    }

    private void refresh() {
        BigDecimal total = ledger.getWallets().stream().map(Wallet::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add);
        int count = ledger.getWallets().size();
        treasury.setText("Treasury " + Theme.peso(total));
        pouches.setText(count + (count == 1 ? " pouch" : " pouches"));
        today.setText(TODAY.format(LocalDate.now(ledger.getZone())));
        saved.setText(dirty ? "Not saved" : "Saved");
        saved.setForeground(dirty ? Theme.RED : Theme.LEAF);
        for (Place each : Place.values()) slots[each.ordinal()].setSelected(each == place);
        revalidate();
        repaint();
    }

    /** The Rest slot asks first, so that pressing 0 by accident does not end the game. */
    void rest() {
        if (ask(Sound.REST, "Rest for today?", "Your coins are tucked away and the farm will be here tomorrow.", null,
                "Save and quit", "Keep farming") == 0) leave();
    }

    /** Saves anything unsaved, then quits. On failure the player can retry, quit anyway, or go on playing. */
    void leave() {
        while (dirty) {
            try {
                save();
            } catch (IOException e) {
                int choice = ask(Sound.BONK, "Save failed", e.getMessage(), null, "Try again", "Quit without saving", "Keep farming");
                if (choice == 2) return;
                if (choice == 1 && ask(Sound.ASK, "Lose the latest changes?", "Everything since the last save will be gone.", null,
                        "Quit and lose them", "Go back") == 0) break;
            }
        }
        exit.accept(0);
    }

    /** Ends the game when the ledger cannot be opened. */
    void stop(String reason) {
        ask(Sound.BONK, "Storage error", reason + "\nBursa stopped. Any existing data file was preserved.", null, "Close");
        exit.accept(1);
    }

    /** Overridden by the tests, which have no window to click. */
    int ask(Sound sound, String title, String message, JComponent extra, String... choices) {
        play(sound);
        return GameDialog.ask(this, title, message, extra, choices);
    }

    private void beat() {
        tick++;
        sprout.tick();
        repaint();
    }

    @Override protected void paintComponent(Graphics g) {
        scenery.paint(g, getWidth(), getHeight(), tick, ledger == null);
    }
}
