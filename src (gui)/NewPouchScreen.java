import java.util.Arrays;
import javax.swing.JTextField;

@SuppressWarnings("serial")
final class NewPouchScreen extends Screen {
    NewPouchScreen(BursaGui game) {
        super(game, Place.NEW_POUCH);
        JTextField name = Theme.field("name", "");
        WalletType[] types = WalletType.values();
        Theme.Choice[] choices = Arrays.stream(types)
                .map(type -> new Theme.Choice(type.name(), words(type), Sprites.icon(type.name(), 2)))
                .toArray(Theme.Choice[]::new);
        put(0, 0, 2, "Name", name);
        put(0, 1, 2, "Type", choices(choices));
        first = name;
        submit("Plant pouch", Place.FARM, () -> {
            WalletType type = Arrays.stream(types).filter(t -> choices[t.ordinal()].isSelected()).findFirst().orElseThrow();
            Wallet wallet = game.ledger().createWallet(name.getText(), type);
            game.select(wallet);
            return new BursaGui.News(Sound.PLANT, wallet.getName() + " is planted. Use the Journal to add its first coins.");
        });
    }

    static String words(WalletType type) {
        return switch (type) {
            case PERSONAL -> "Personal";
            case ORGANIZATION -> "Organization";
            case SAVINGS -> "Savings";
            case E_WALLET -> "E-Wallet";
        };
    }
}
