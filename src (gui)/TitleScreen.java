import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.io.IOException;
import java.util.Arrays;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;

/** The opening scene. It loads the ledger, asking for the password when the file is encrypted. */
@SuppressWarnings("serial")
final class TitleScreen extends JPanel {
    private final BursaGui game;
    private final JPasswordField password = Theme.password("password");
    private final JTextArea error = Theme.text("", 20, Theme.RED);
    private final JButton start;
    private final JPanel card = Theme.framed(Theme.PARCHMENT, new BorderLayout(0, 12), 20);
    private int attempts = 5;

    TitleScreen(BursaGui game, boolean encrypted) {
        super(new GridBagLayout());
        this.game = game;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(150, 0, 0, 0)); // The logo is part of the scenery above.
        error.setName("error");
        start = new Theme.Button("start", encrypted ? "Unlock the farm" : "Start farming", Theme.LEAF, this::start);
        card.setPreferredSize(new Dimension(420, encrypted ? 250 : 132));
        card.add(Theme.centered(Theme.label("The little ledger adventure", 26, Theme.TURNIP)), BorderLayout.NORTH);
        card.add(start, BorderLayout.SOUTH);
        if (encrypted) {
            JLabel caption = Theme.label("Ledger password", 20, Theme.INK);
            caption.setLabelFor(password);
            JPanel lock = Theme.clear(new BorderLayout(0, 2));
            lock.add(caption, BorderLayout.NORTH);
            lock.add(password, BorderLayout.CENTER);
            lock.add(error, BorderLayout.SOUTH);
            error.setRows(2);
            card.add(lock, BorderLayout.CENTER);
        }
        add(card, new GridBagConstraints());
    }

    /** Sprout waits on top of the card. */
    @Override protected void paintComponent(Graphics g) {
        Sprites.draw(g, Sprites.get(game.tick() % 34 < 2 ? "sprout-blink" : "sprout"),
                card.getX() + card.getWidth() - 110, card.getY() - 84, Scenery.PIXEL);
    }

    @Override public void addNotify() {
        super.addNotify();
        getRootPane().setDefaultButton(start);
    }

    // shortcut: key derivation runs on the UI thread for a fraction of a second, use a SwingWorker if it ever grows
    private void start() {
        char[] typed = password.getPassword();
        try {
            game.begin(game.storage().load(typed));
        } catch (StorageManager.WrongPasswordException e) {
            attempts--;
            password.setText("");
            error.setText(e.getMessage() + " Attempts left: " + attempts);
            if (attempts == 0) game.stop("Too many wrong passwords.");
            else game.play(Sound.BONK);
        } catch (IOException e) {
            game.stop(e.getMessage());
        } finally {
            Arrays.fill(typed, '\0');
        }
    }
}
