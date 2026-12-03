import java.awt.Component;
import java.awt.Container;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

/**
 * Dependency-free checks that fill in and click the real screens, without opening a window.
 * After run.ps1 has compiled the sources: java "-Djava.awt.headless=true" -cp "out;src (gui)" GuiTest
 */
public final class GuiTest {
    private static final Deque<Integer> ANSWERS = new ArrayDeque<>();
    private static final List<Integer> EXITS = new ArrayList<>();
    private static final List<Sound> HEARD = new ArrayList<>();

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> { // On Swing's own thread, so animation beats cannot slip in between two steps.
            try {
                run();
                System.out.println("All Bursa GUI checks passed.");
                System.exit(0); // The animation timer would keep the JVM alive, also after a failure.
            } catch (Throwable e) {
                e.printStackTrace();
                System.exit(1);
            }
        });
    }

    private static void run() throws Exception {
        sounds();
        Path directory = Files.createTempDirectory("bursa-gui-test-");
        try {
            Path data = directory.resolve("ledger.dat");
            try (StorageManager storage = new StorageManager(data)) { playThrough(storage); }
            try (StorageManager storage = new StorageManager(data)) { unlock(storage); }
            failedSave(directory.resolve("broken.dat"));
            corruptFile(directory.resolve("corrupt.dat"));
        } finally {
            try (Stream<Path> files = Files.list(directory)) {
                for (Path file : files.toList()) Files.delete(file);
            }
            Files.delete(directory);
        }
    }

    /** Every sound is different, short, audible, and free of clipping and of clicks at its ends. */
    private static void sounds() {
        Set<String> shapes = new HashSet<>();
        for (Sound sound : Sound.values()) {
            short[] wave = sound.samples();
            int peak = 0;
            for (short sample : wave) peak = Math.max(peak, Math.abs(sample));
            check(wave.length > Sound.RATE / 50 && wave.length < Sound.RATE * 3 / 2, sound + " lasts " + wave.length + " samples");
            check(peak > 1500 && peak < 32000, sound + " peaks at " + peak);
            check(Math.abs(wave[0]) < 600 && Math.abs(wave[wave.length - 1]) < 600, sound + " clicks at an end");
            check(shapes.add(Arrays.toString(wave)), sound + " is not unique");
        }
    }

    private static void playThrough(StorageManager storage) throws Exception {
        BursaGui game = game(storage);
        boolean wasLoud = game.loud;
        game.loud = true;
        click(game, "start");
        LedgerService ledger = game.ledger();
        equal(Place.FARM, game.place(), "Start opens the farm");
        heard(Sound.START);
        click(game, "slot-2");
        heard(Sound.STEP);

        // Screens that need a pouch lead to the first one instead of failing.
        game.open(Place.ENTRY);
        equal(Place.NEW_POUCH, game.place(), "No pouch yet");
        type(game, "name", " ");
        click(game, "submit");
        check(!error(game).isEmpty() && ledger.getWallets().isEmpty(), "Blank name is refused");

        newPouch(game, "Daily", "PERSONAL");
        equal(Place.FARM, game.place(), "Back to the farm after planting");
        heard(Sound.PLANT);
        equal(1, storage.load().getWallets().size(), "New pouch is autosaved");
        newPouch(game, "daily", "SAVINGS");
        check(error(game).contains("already exists"), "Duplicate name: " + error(game));
        heard(Sound.BONK);
        equal("daily", ((JTextComponent) find(game, "name")).getText(), "Typed text survives an error");
        newPouch(game, "Emergency", "SAVINGS");
        Wallet daily = ledger.getWallets().get(0);
        Wallet emergency = ledger.getWallets().get(1);
        equal(WalletType.SAVINGS, emergency.getType(), "Chosen type");
        equal(0, FarmScreen.growth(emergency), "Empty pouch is bare soil");

        // Entries.
        entry(game, daily, "INCOME", "1,000", "Salary", "");
        heard(Sound.INCOME);
        entry(game, daily, "EXPENSE", "125.50", "Food", "");
        heard(Sound.EXPENSE);
        equal(new BigDecimal("874.50"), daily.getBalance(), "Income and expense");
        equal(2, storage.load().getWallet(daily.getId()).getHistory().size(), "Entries are autosaved");
        LocalDate lastWeek = LocalDate.now(ledger.getZone()).minusDays(7);
        entry(game, daily, "INCOME", "5", "Gift", lastWeek.toString());
        equal(lastWeek.atTime(LocalTime.NOON), daily.getHistory().get(0).getTimestamp()
                .atZone(ledger.getZone()).toLocalDateTime(), "Past date is stamped at noon");
        for (String[] bad : new String[][] {
                {"9999", "Food", ""}, {"1E+3", "Food", ""}, {"", "Food", ""}, {"1", " ", ""}, {"1", "Food", "yesterday"},
                {"1,50", "Food", ""}, {"1", "\u00a0", ""}, {"1", "Food", "-2026-01-02"},
                {"1", "Food", LocalDate.now(ledger.getZone()).plusDays(1).toString()}}) {
            entry(game, daily, "EXPENSE", bad[0], bad[1], bad[2]);
            check(!error(game).isEmpty(), "Refused entry explains itself: " + String.join("/", bad));
        }
        equal(3, daily.getHistory().size(), "Refused entries change nothing");

        // Transfer.
        game.open(Place.COURIER);
        choose(game, "pouch", daily);
        choose(game, "destination", daily);
        type(game, "amount", "250");
        click(game, "submit");
        check(error(game).contains("two different"), "Same pouch: " + error(game));
        choose(game, "destination", emergency);
        click(game, "submit");
        equal(new BigDecimal("250.00"), emergency.getBalance(), "Transfer arrives");
        heard(Sound.COURIER);

        // Budget for the month shown by the stepper.
        game.open(Place.RATIONS);
        choose(game, "pouch", daily);
        click(game, "next-month");
        type(game, "amount", "300");
        click(game, "submit");
        equal(new BigDecimal("300.00"), daily.getBudgets().get(YearMonth.now(ledger.getZone()).plusMonths(1)).getLimit(), "Budget");
        heard(Sound.RATION);
        String nextMonth = YearMonth.now(ledger.getZone()).plusMonths(1).toString();
        ANSWERS.add(1);
        click(game, "remove-" + nextMonth);
        equal(1, daily.getBudgets().size(), "Cancelled removal keeps the budget");
        heard(Sound.ASK);
        ANSWERS.add(0);
        click(game, "remove-" + nextMonth);
        equal(0, daily.getBudgets().size(), "Budget removed");
        heard(Sound.UPROOT);
        equal(0, storage.load().getWallet(daily.getId()).getBudgets().size(), "Budget removal is autosaved");

        // Quests: stack order, reorder, remove with confirmation.
        quest(game, emergency, "Laptop", "500");
        heard(Sound.QUEST);
        equal(2, FarmScreen.growth(emergency), "Half-full quest is a leafy turnip");
        quest(game, emergency, "Phone", "200");
        click(game, "up-1");
        equal("Phone", emergency.getSavingsGoals().get(0).getName(), "Quest moved up");
        heard(Sound.TRIUMPH); // Moving it up filled it.
        click(game, "down-0");
        heard(Sound.SHUFFLE);
        click(game, "up-1");
        ANSWERS.add(1);
        click(game, "remove-1");
        equal(2, emergency.getSavingsGoals().size(), "Cancelled removal keeps the quest");
        heard(Sound.ASK);
        ANSWERS.add(0);
        click(game, "remove-1");
        equal(1, emergency.getSavingsGoals().size(), "Quest removed");
        heard(Sound.UPROOT);
        equal(3, FarmScreen.growth(emergency), "Finished quests are ripe");

        // Report lists this month's categories.
        game.open(Place.HARVEST);
        choose(game, "pouch", daily);
        equal(YearMonth.now(ledger.getZone()).plusMonths(1), game.month(), "Month is shared between screens");
        click(game, "previous-month");
        check(texts(game).contains("Food"), "Report shows the category: " + texts(game));

        // Corrections.
        game.open(Place.INSPECT);
        choose(game, "pouch", daily);
        JList<?> journal = (JList<?>) find(game, "journal");
        journal.setSelectedIndex(0); // Newest first: the transfer.
        ANSWERS.add(1);
        click(game, "remove-entry");
        equal(new BigDecimal("250.00"), emergency.getBalance(), "Cancelled removal keeps the transfer");
        journal.setSelectedIndex(0);
        ANSWERS.add(0);
        click(game, "remove-entry");
        equal(new BigDecimal("0.00"), emergency.getBalance(), "Both transfer halves removed");
        type(game, "name", "Emergency");
        click(game, "rename");
        check(error(game).contains("already exists"), "Rename clash: " + error(game));
        type(game, "name", "<html><b>Cash");
        click(game, "rename");
        equal("<html><b>Cash", daily.getName(), "Renamed");
        heard(Sound.SCRIBBLE);
        for (Place place : Place.values()) {
            game.open(place);
            each(game, c -> check(!(c instanceof JComponent j) || j.getClientProperty("html") == null,
                    "User text must never be rendered as HTML on " + place));
        }

        // Delete: keep, then move the coins out first.
        game.open(Place.INSPECT);
        choose(game, "pouch", daily);
        ANSWERS.add(2);
        click(game, "delete");
        equal(2, ledger.getWallets().size(), "Cancelled delete");
        ANSWERS.add(0);
        click(game, "delete");
        equal(1, ledger.getWallets().size(), "Deleted");
        equal(new BigDecimal("879.50"), emergency.getBalance(), "Coins moved before deleting");
        equal(Place.FARM, game.place(), "Back to the farm");

        // Password.
        game.open(Place.TOOLSHED);
        type(game, "new-password", "correct horse");
        type(game, "repeat-password", "correct house");
        click(game, "set-password");
        check(error(game).contains("did not match") && !storage.hasPassword(), "Mismatch: " + error(game));
        type(game, "new-password", "correct horse");
        type(game, "repeat-password", "correct horse");
        click(game, "set-password");
        check(storage.hasPassword() && storage.fileIsEncrypted(), "Password encrypts the file at once");
        heard(Sound.LOCK);
        type(game, "current-password", "wrong one");
        click(game, "remove-password");
        check(error(game).contains("Wrong password") && storage.hasPassword(), "Removal needs the current password");

        click(game, "export");
        try (Stream<Path> files = Files.list(storage.getFile().getParent())) {
            equal(1L, files.filter(f -> f.toString().endsWith(".csv")).count(), "CSV exported");
        }
        heard(Sound.PRINT);

        // The switch is pressed twice, which leaves the player's own setting as it was.
        click(game, "sound");
        check(game.loud != wasLoud, "Sound switch");
        click(game, "sound");
        equal(wasLoud, game.loud, "Sound switch back");
        game.loud = false;
        HEARD.clear();
        game.play(Sound.STEP);
        equal(List.of(), HEARD, "Muted");
        game.loud = true;

        type(game, "current-password", "correct horse");
        ANSWERS.add(0);
        click(game, "remove-password");
        heard(Sound.UNLOCK);
        type(game, "new-password", "correct horse");
        type(game, "repeat-password", "correct horse");
        click(game, "set-password");

        ANSWERS.add(1);
        game.rest();
        equal(List.of(), EXITS, "Cancelled rest keeps playing");
        heard(Sound.REST);
        ANSWERS.add(0);
        game.rest();
        equal(List.of(0), EXITS, "Rest exits");
        EXITS.clear();
    }

    private static void unlock(StorageManager storage) {
        BursaGui game = game(storage);
        type(game, "password", "nope nope");
        click(game, "start");
        check(error(game).contains("Attempts left: 4") && game.ledger() == null, "Wrong password: " + error(game));
        type(game, "password", "correct horse");
        click(game, "start");
        equal(1, game.ledger().getWallets().size(), "Unlocked");

        BursaGui locked = game(storage);
        for (int i = 0; i < 5; i++) {
            check(EXITS.isEmpty(), "Still has attempts");
            type(locked, "password", "nope nope");
            if (i == 4) ANSWERS.add(0);
            click(locked, "start");
        }
        equal(List.of(1), EXITS, "Five wrong passwords close the game");
        EXITS.clear();
    }

    private static void failedSave(Path data) throws Exception {
        StorageManager storage = new StorageManager(data);
        BursaGui game = game(storage);
        click(game, "start");
        storage.close(); // Every save now fails.
        game.loud = true;
        newPouch(game, "Kept", "PERSONAL");
        heard(Sound.BONK); // Not the cheerful planting sound: the change is not safe yet.
        equal(1, game.ledger().getWallets().size(), "The change stays in memory");
        check(texts(game).contains("Not saved"), "The failed save is visible: " + texts(game));
        ANSWERS.addAll(List.of(0, 2)); // Retry, then keep playing.
        game.leave();
        equal(List.of(), EXITS, "Keep playing after a failed save");
        ANSWERS.addAll(List.of(1, 1, 1, 0)); // Quit, change your mind, quit, confirm.
        game.leave();
        equal(List.of(0), EXITS, "Quitting unsaved needs a second yes");
        EXITS.clear();
    }

    private static void corruptFile(Path data) throws Exception {
        Files.writeString(data, "damaged file");
        try (StorageManager storage = new StorageManager(data)) {
            BursaGui game = game(storage);
            ANSWERS.add(0);
            click(game, "start");
            equal(List.of(1), EXITS, "A corrupt file stops the game");
            EXITS.clear();
        }
        equal("damaged file", Files.readString(data), "Corrupt data preserved");
    }

    /** The real game with scripted dialog answers. An unexpected dialog fails the run. */
    private static BursaGui game(StorageManager storage) {
        return new BursaGui(storage, EXITS::add) {
            private static final long serialVersionUID = 1L;
            @Override void emit(Sound sound) { HEARD.add(sound); }
            @Override int ask(Sound sound, String title, String message, JComponent extra, String... choices) {
                play(sound);
                check(!ANSWERS.isEmpty(), "Unexpected dialog: " + title + " / " + message);
                return ANSWERS.remove();
            }
        };
    }

    /** The last sound was this one. */
    private static void heard(Sound expected) {
        check(!HEARD.isEmpty() && HEARD.get(HEARD.size() - 1) == expected, "Expected " + expected + ", heard " + HEARD);
        HEARD.clear();
    }

    private static void newPouch(BursaGui game, String name, String type) {
        game.open(Place.NEW_POUCH);
        type(game, "name", name);
        click(game, type);
        click(game, "submit");
    }

    private static void entry(BursaGui game, Wallet wallet, String type, String amount, String category, String date) {
        game.open(Place.ENTRY);
        choose(game, "pouch", wallet);
        click(game, type);
        type(game, "amount", amount);
        type(game, "category", category);
        type(game, "date", date);
        click(game, "submit");
    }

    private static void quest(BursaGui game, Wallet wallet, String name, String target) {
        game.open(Place.QUESTS);
        choose(game, "pouch", wallet);
        type(game, "name", name);
        type(game, "amount", target);
        click(game, "submit");
    }

    private static String error(BursaGui game) { return ((JTextComponent) find(game, "error")).getText(); }
    private static void type(BursaGui game, String name, String text) { ((JTextComponent) find(game, name)).setText(text); }
    private static void click(BursaGui game, String name) { ((AbstractButton) find(game, name)).doClick(0); }
    private static void choose(BursaGui game, String name, Wallet wallet) { ((JComboBox<?>) find(game, name)).setSelectedItem(wallet); }

    private static Component find(BursaGui game, String name) {
        List<Component> found = new ArrayList<>();
        each(game, c -> { if (name.equals(c.getName())) found.add(c); });
        check(found.size() == 1, "Expected one component named " + name + " on " + game.place() + ", found " + found.size());
        return found.get(0);
    }

    private static List<String> texts(BursaGui game) {
        List<String> texts = new ArrayList<>();
        each(game, c -> { if (c instanceof JLabel label) texts.add(label.getText()); });
        return texts;
    }

    private static void each(Container parent, java.util.function.Consumer<Component> action) {
        for (Component child : parent.getComponents()) {
            action.accept(child);
            if (child instanceof Container container) each(container, action);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
    private static void equal(Object expected, Object actual, String message) {
        check(expected.equals(actual), message + ": expected " + expected + ", got " + actual);
    }
}
