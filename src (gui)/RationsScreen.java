import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextField;

@SuppressWarnings("serial")
final class RationsScreen extends Screen {
    private final Wallet wallet;

    RationsScreen(BursaGui game) {
        super(game, Place.RATIONS);
        wallet = game.selected();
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
                .map(this::removableRow).toList();
        listBeside(list("Rations for " + wallet.getName(), "No rations yet. Set a limit to see spending against it.", rows));
    }

    private JPanel removableRow(MonthlyBudget budget) {
        YearMonth month = budget.getMonth();
        JButton remove = new Theme.Button("remove-" + month, "Remove", Theme.PARCHMENT, () -> game.act(this, Place.RATIONS, () -> {
            if (game.ask(Sound.ASK, "Remove this ration?", "The " + month + " limit of " + Theme.peso(budget.getLimit())
                    + " will be gone. Its expenses stay in the journal.", null, "Remove ration", "Keep it") != 0) return null;
            game.ledger().removeBudget(wallet.getId(), month);
            return new BursaGui.News(Sound.UPROOT, "Ration for " + month + " removed.");
        }));
        remove.getAccessibleContext().setAccessibleName("Remove the " + month + " ration");
        JPanel tools = Theme.clear(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        tools.add(remove);
        JPanel row = Theme.clear(new BorderLayout(0, 6));
        row.add(row(wallet, budget, game.ledger().getZone(), month.toString()), BorderLayout.CENTER);
        row.add(tools, BorderLayout.SOUTH);
        return row;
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
