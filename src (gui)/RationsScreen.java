import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import javax.swing.JPanel;
import javax.swing.JTextField;

@SuppressWarnings("serial")
final class RationsScreen extends Screen {
    RationsScreen(BursaGui game) {
        super(game, Place.RATIONS);
        Wallet wallet = game.selected();
        JTextField amount = Theme.field("amount", "");
        put(0, 0, 2, "Pouch", pouch(true));
        put(0, 1, 2, "Month", monthPicker(false));
        put(0, 2, 2, "Spending limit (PHP)", amount);
        first = amount;
        submit("Save ration", Place.RATIONS, () -> {
            YearMonth month = game.month();
            BigDecimal limit = amount(amount);
            game.ledger().setBudget(wallet.getId(), month, limit);
            return new BursaGui.News(Sound.RATION, "Ration for " + month + " is " + Theme.peso(limit) + ".");
        });
        List<JPanel> rows = wallet.getBudgets().values().stream()
                .sorted(Comparator.comparing(MonthlyBudget::getMonth).reversed())
                .map(budget -> row(wallet, budget, game.ledger().getZone(), budget.getMonth().toString())).toList();
        listBeside(list("Rations for " + wallet.getName(), "No rations yet. Set a limit to see spending against it.", rows));
    }

    static JPanel row(Wallet wallet, MonthlyBudget budget, ZoneId zone, String name) {
        BigDecimal spent = wallet.expensesFor(budget.getMonth(), zone);
        BigDecimal left = budget.remaining(spent);
        boolean over = left.signum() < 0;
        return Theme.row(name, over ? Theme.peso(left.negate()) + " over " + Theme.peso(budget.getLimit())
                        : Theme.peso(left) + " left of " + Theme.peso(budget.getLimit()),
                new Theme.Bar(share(spent, budget.getLimit()), over ? Theme.RED : Theme.LEAF));
    }
}
