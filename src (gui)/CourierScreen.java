import java.math.BigDecimal;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JTextField;

@SuppressWarnings("serial")
final class CourierScreen extends Screen {
    CourierScreen(BursaGui game) {
        super(game, Place.COURIER);
        List<Wallet> wallets = game.ledger().getWallets();
        Wallet other = wallets.stream().filter(w -> w != game.selected()).findFirst().orElse(game.selected());
        JComboBox<Wallet> destination = pouches("destination", other);
        JTextField amount = Theme.field("amount", "");
        JTextField date = Theme.field("date", "");
        put(0, 0, 1, "From", pouch(false));
        put(1, 0, 1, "To", destination);
        put(0, 1, 1, "Amount (PHP)", amount);
        put(1, 1, 1, "Date (YYYY-MM-DD, blank = now)", date);
        first = amount;
        submit("Send coins", Place.COURIER, () -> {
            Wallet to = (Wallet) destination.getSelectedItem();
            BigDecimal value = amount(amount);
            game.ledger().transfer(game.selected().getId(), to.getId(), value, when(date), "Transfer");
            return new BursaGui.News(Sound.COURIER, Theme.peso(value) + " delivered to " + to.getName() + ".");
        });
        if (wallets.size() < 2) fail("Plant a second pouch first, so the courier has somewhere to go.");
    }
}
