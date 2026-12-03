import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import javax.swing.JPanel;

@SuppressWarnings("serial")
final class HarvestScreen extends Screen {
    HarvestScreen(BursaGui game) {
        super(game, Place.HARVEST);
        Wallet wallet = game.selected();
        ZoneId zone = game.ledger().getZone();
        BigDecimal total = wallet.expensesFor(game.month(), zone);
        put(0, 0, 2, "Pouch", pouch(true));
        put(0, 1, 2, "Month", monthPicker(true));
        put(0, 2, 2, "Total spent", Theme.label(Theme.peso(total), 34, Theme.TURNIP));
        List<JPanel> rows = wallet.expensesByCategory(game.month(), zone).entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .map(e -> Theme.row(e.getKey(), Theme.peso(e.getValue())
                        + String.format(" (%.0f%%)", 100 * share(e.getValue(), total)),
                        new Theme.Bar(share(e.getValue(), total), Theme.TURNIP))).toList();
        listBeside(list("Where the coins went", "No expenses this month. A quiet harvest!", rows));
    }
}
