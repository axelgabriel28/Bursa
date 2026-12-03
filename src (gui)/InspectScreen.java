import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;

@SuppressWarnings("serial")
final class InspectScreen extends Screen {
    private final Wallet wallet;

    InspectScreen(BursaGui game) {
        super(game, Place.INSPECT);
        wallet = game.selected();
        JTextField name = Theme.field("name", wallet.getName());
        JPanel balance = Theme.clear(new BorderLayout());
        balance.add(Theme.label(Theme.peso(wallet.getBalance()), 34, Theme.TURNIP));
        put(0, 0, 2, "Pouch", pouch(true));
        put(0, 1, 2, NewPouchScreen.words(wallet.getType()) + " balance", balance);
        MonthlyBudget budget = wallet.getBudgets().get(YearMonth.now(game.ledger().getZone()));
        if (budget != null) put(0, 2, 2, null, RationsScreen.row(wallet, budget, game.ledger().getZone(), "Ration"));
        List<SavingsGoal> goals = wallet.getSavingsGoals();
        if (!goals.isEmpty()) {
            put(0, 3, 2, null, Theme.row("Quests", FarmScreen.questsReached(wallet) + " of " + goals.size() + " reached",
                    new Theme.Bar(FarmScreen.questShare(wallet), Theme.LEAF)));
        }
        put(0, 4, 2, "Change the name", name);
        JPanel tools = Theme.clear(new GridLayout(1, 2, 8, 0));
        tools.add(new Theme.Button("rename", "Rename", Theme.WOOD, () -> game.act(this, Place.INSPECT, () -> {
            game.ledger().renameWallet(wallet.getId(), name.getText());
            return new BursaGui.News(Sound.SCRIBBLE, "The sign now says " + wallet.getName() + ".");
        })));
        tools.add(new Theme.Button("delete", "Delete", Theme.RED, () -> game.act(this, Place.FARM, this::delete)));
        put(0, 5, 2, null, tools);
        listBeside(journal());
    }

    private JPanel journal() {
        List<Transaction> newestFirst = new ArrayList<>(wallet.getHistory());
        Collections.reverse(newestFirst);
        if (newestFirst.isEmpty()) {
            return titled("Coin journal", Theme.text("No entries yet. Your story starts with a coin.", 22, Theme.MUTED));
        }
        JList<Transaction> journal = new JList<>(newestFirst.toArray(Transaction[]::new)) {
            @Override public boolean getScrollableTracksViewportWidth() { return true; } // Never hides the amounts.
        };
        journal.setName("journal");
        journal.setOpaque(false);
        journal.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        journal.setCellRenderer(new EntryRow());
        journal.getAccessibleContext().setAccessibleName("Coin journal, newest first");
        JPanel footer = Theme.clear(new BorderLayout(8, 0));
        footer.add(Theme.label("Made a mistake? Choose the entry.", 20, Theme.MUTED), BorderLayout.CENTER);
        footer.add(new Theme.Button("remove-entry", "Remove entry", Theme.WOOD,
                () -> game.act(this, Place.INSPECT, () -> remove(journal.getSelectedValue()))), BorderLayout.EAST);
        JPanel panel = Theme.clear(new BorderLayout(0, 8));
        panel.add(Theme.scroll(journal), BorderLayout.CENTER);
        panel.add(footer, BorderLayout.SOUTH);
        return titled("Coin journal", panel);
    }

    private BursaGui.News remove(Transaction entry) {
        if (entry == null) throw new IllegalArgumentException("Choose an entry in the journal first.");
        String twin = entry.getTransferId() == null ? ""
                : "\nThis is a transfer: the matching entry in the other pouch is removed too.";
        if (game.ask(Sound.ASK, "Remove this entry?", String.join("   ", words(entry)) + twin, null,
                "Remove entry", "Keep it") != 0) return null;
        game.ledger().removeTransaction(wallet.getId(), entry.getId());
        return new BursaGui.News(Sound.UPROOT,
                "Entry removed. " + wallet.getName() + " now holds " + Theme.peso(wallet.getBalance()) + ".");
    }

    private BursaGui.News delete() {
        BigDecimal balance = wallet.getBalance();
        List<Wallet> others = game.ledger().getWallets().stream().filter(w -> w != wallet).toList();
        String title = "Delete " + wallet.getName() + "?";
        String gone = "Its journal, rations, and quests are deleted with it. This cannot be undone.";
        if (balance.signum() == 0 || others.isEmpty()) {
            String coins = balance.signum() == 0 ? "" : Theme.peso(balance) + " will leave the treasury. ";
            if (game.ask(Sound.ASK, title, coins + gone, null, "Delete pouch", "Keep it") != 0) return null;
        } else {
            JComboBox<Wallet> destination = Theme.combo("destination", others, Wallet::getName);
            destination.getAccessibleContext().setAccessibleName("Move the coins to");
            int choice = game.ask(Sound.ASK, title, gone + "\n\nIt still holds " + Theme.peso(balance) + ". Move the coins to:",
                    destination, "Move coins, then delete", "Delete coins too", "Keep it");
            if (choice != 0 && choice != 1) return null;
            if (choice == 0) {
                Wallet heir = (Wallet) destination.getSelectedItem();
                game.ledger().transfer(wallet.getId(), heir.getId(), balance, Instant.now(), "Closing transfer");
            }
        }
        game.ledger().deleteWallet(wallet.getId());
        return new BursaGui.News(Sound.UPROOT, wallet.getName() + " was deleted.");
    }

    /** Date, signed amount, and description, split from the console's journal line so both always agree. */
    private String[] words(Transaction entry) {
        String line = Main.entry(entry, game.ledger());
        String[] rest = line.substring(16).strip().split("  ", 2);
        return new String[] {line.substring(0, 16), rest[0], rest[1]};
    }

    private final class EntryRow extends JPanel implements ListCellRenderer<Transaction> {
        private final JLabel date = Theme.label("", 20, Theme.MUTED);
        private final JLabel what = Theme.label("", 22, Theme.INK);
        private final JLabel amount = Theme.label("", 22, Theme.INK);

        EntryRow() {
            super(new BorderLayout(14, 0));
            add(date, BorderLayout.WEST);
            add(what, BorderLayout.CENTER);
            add(amount, BorderLayout.EAST);
            date.setPreferredSize(new Dimension(134, 20));
            setPreferredSize(new Dimension(100, 36));
        }

        @Override public Component getListCellRendererComponent(JList<? extends Transaction> list, Transaction entry,
                                                                int index, boolean selected, boolean focused) {
            String[] words = words(entry);
            date.setText(words[0]);
            amount.setText(words[1]);
            what.setText(words[2]);
            amount.setForeground(selected ? Theme.INK : words[1].startsWith("+") ? Theme.LEAF : Theme.RED);
            setBackground(selected ? Theme.COIN : index % 2 == 0 ? Theme.FIELD : Theme.PARCHMENT);
            setBorder(focused ? BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.TURNIP, 2),
                    BorderFactory.createEmptyBorder(0, 8, 0, 8)) : BorderFactory.createEmptyBorder(2, 10, 2, 10));
            getAccessibleContext().setAccessibleName(String.join(", ", words));
            return this;
        }
    }
}
