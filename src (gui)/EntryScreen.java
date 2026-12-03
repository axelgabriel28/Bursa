import java.math.BigDecimal;
import javax.swing.JTextField;

@SuppressWarnings("serial")
final class EntryScreen extends Screen {
    EntryScreen(BursaGui game) {
        super(game, Place.ENTRY);
        Theme.Choice expense = new Theme.Choice("EXPENSE", "- Expense", null);
        Theme.Choice income = new Theme.Choice("INCOME", "+ Income", null);
        JTextField amount = Theme.field("amount", "");
        JTextField category = Theme.field("category", "");
        JTextField date = Theme.field("date", "");
        put(0, 0, 1, "Pouch", pouch(false));
        put(1, 0, 1, "Type", choices(expense, income));
        put(0, 1, 1, "Amount (PHP)", amount);
        put(1, 1, 1, "Category, such as Salary or Food", category);
        put(0, 2, 1, "Date (YYYY-MM-DD, blank = now)", date);
        first = amount;
        submit("Record entry", Place.ENTRY, () -> {
            Wallet wallet = game.selected();
            boolean earned = income.isSelected();
            BigDecimal value = amount(amount);
            game.ledger().addTransaction(wallet.getId(), earned ? TransactionType.INCOME : TransactionType.EXPENSE,
                    value, category.getText(), when(date));
            return new BursaGui.News(earned ? Sound.INCOME : Sound.EXPENSE, (earned ? "Added " : "Spent ") + Theme.peso(value) + ". "
                    + wallet.getName() + " now holds " + Theme.peso(wallet.getBalance()) + ".");
        });
    }
}
