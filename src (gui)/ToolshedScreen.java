import java.awt.GridLayout;
import java.io.IOException;
import java.util.Arrays;
import javax.swing.JPanel;
import javax.swing.JPasswordField;

@SuppressWarnings("serial")
final class ToolshedScreen extends Screen {
    private final JPasswordField current = Theme.password("current-password");
    private final JPasswordField fresh = Theme.password("new-password");
    private final JPasswordField repeat = Theme.password("repeat-password");

    ToolshedScreen(BursaGui game) {
        super(game, Place.TOOLSHED);
        boolean locked = game.storage().hasPassword();
        put(0, 0, 2, null, Theme.text((locked ? "This ledger is encrypted. " : "This ledger is not encrypted. A password protects the file. ")
                + "There is no recovery: if you forget the password, the ledger cannot be opened.", 20, Theme.INK));
        if (locked) put(0, 1, 2, "Current password", current);
        put(0, 2, 1, "New password (at least " + StorageManager.MIN_PASSWORD_LENGTH + " characters)", fresh);
        put(1, 2, 1, "Type it again", repeat);
        JPanel tools = Theme.clear(new GridLayout(1, 0, 8, 0));
        JPanel settings = Theme.clear(new GridLayout(1, 0, 8, 0));
        tools.add(new Theme.Button("set-password", locked ? "Change password" : "Set password", Theme.LEAF,
                () -> game.act(this, Place.TOOLSHED, this::setPassword)));
        if (locked) {
            tools.add(new Theme.Button("remove-password", "Remove password", Theme.RED,
                    () -> game.act(this, Place.TOOLSHED, this::removePassword)));
        }
        tools.add(new Theme.Button("export", "Export to CSV", Theme.WOOD, () -> game.act(this, Place.TOOLSHED, () ->
                new BursaGui.News(Sound.PRINT, "This copy is NOT encrypted, so anyone with the file can read it: "
                        + Main.exportCsv(game.ledger(), game.storage().getFile())))));
        settings.add(new Theme.Button("motion", game.moving() ? "Animation: on" : "Animation: off", Theme.WOOD, () -> {
            game.setMoving(!game.moving());
            game.reopen();
        }));
        settings.add(new Theme.Button("sound", game.loud ? "Sound: on" : "Sound: off", Theme.WOOD, () -> {
            game.setLoud(!game.loud);
            game.reopen();
        }));
        put(0, 3, 2, null, tools);
        put(0, 4, 2, null, settings);
        first = locked ? current : fresh;
    }

    private BursaGui.News setPassword() throws IOException {
        if (game.storage().hasPassword()) requireCurrent();
        char[] one = fresh.getPassword();
        char[] two = repeat.getPassword();
        try {
            if (!Arrays.equals(one, two)) throw new IllegalArgumentException("Passwords did not match.");
            game.storage().setPassword(one);
        } finally {
            Arrays.fill(one, '\0');
            Arrays.fill(two, '\0');
        }
        return new BursaGui.News(Sound.LOCK, "Password set. Keep it somewhere safe, because I cannot recover it.");
    }

    private BursaGui.News removePassword() throws IOException {
        requireCurrent();
        if (game.ask(Sound.ASK, "Remove the password?", "The ledger will be saved unencrypted.", null,
                "Remove password", "Keep it") != 0) return null;
        game.storage().setPassword(null);
        return new BursaGui.News(Sound.UNLOCK, "Password removed. The ledger is saved unencrypted.");
    }

    private void requireCurrent() throws IOException {
        char[] typed = current.getPassword();
        try {
            if (!game.storage().passwordMatches(typed)) throw new IllegalArgumentException("Wrong password.");
        } finally {
            Arrays.fill(typed, '\0');
        }
    }
}
