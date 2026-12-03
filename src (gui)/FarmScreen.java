import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.IntStream;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.plaf.basic.BasicButtonUI;

/** The satchel as a field: one plot per pouch, with turnips that grow as its quests fill. */
@SuppressWarnings("serial")
final class FarmScreen extends JPanel {
    private static final int COLUMNS = 4;

    FarmScreen(BursaGui game) {
        super(new BorderLayout());
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(118, 0, 0, 0)); // Leaves the hills and barn in view.
        List<Wallet> wallets = game.ledger().getWallets();
        JPanel plots = Theme.clear(new GridLayout(0, Math.min(COLUMNS, wallets.size() + 1), 16, 12));
        for (Wallet wallet : wallets) plots.add(new Plot(game, wallet));
        plots.add(new Plot(game, null));
        Theme.Column field = new Theme.Column(new FlowLayout(FlowLayout.CENTER, 0, 4));
        field.add(plots);
        add(Theme.scroll(field));
    }

    /** 0 bare soil (no coins), 1 sprout, 2 leafy (a third of the way, or no quests), 3 ripe (all quests reached). */
    static int growth(Wallet wallet) {
        if (wallet.getBalance().signum() == 0) return 0;
        if (wallet.getSavingsGoals().isEmpty()) return 2;
        double share = questShare(wallet);
        return share >= 1 ? 3 : share >= 1 / 3.0 ? 2 : 1;
    }

    static long questsReached(Wallet wallet) {
        List<SavingsGoal> goals = wallet.getSavingsGoals();
        List<BigDecimal> saved = wallet.goalAllocations();
        return IntStream.range(0, goals.size()).filter(i -> goals.get(i).isReached(saved.get(i))).count();
    }

    static double questShare(Wallet wallet) {
        BigDecimal saved = wallet.goalAllocations().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return Screen.share(saved, wallet.getSavingsGoals().stream().map(SavingsGoal::getTarget)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    /** A patch of soil with a signpost. A null wallet is the free patch that plants a new pouch. */
    private static final class Plot extends JButton {
        private static final int SOIL = 112;
        private final BursaGui game;
        private final Wallet wallet;
        private final boolean overRation;

        Plot(BursaGui game, Wallet wallet) {
            this.game = game;
            this.wallet = wallet;
            setUI(new BasicButtonUI());
            setOpaque(false);
            setContentAreaFilled(false);
            setBorder(null);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(236, 190));
            setLayout(null);
            getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "pressed");
            getInputMap().put(KeyStroke.getKeyStroke("released ENTER"), "released");
            YearMonth month = YearMonth.now(game.ledger().getZone());
            MonthlyBudget budget = wallet == null ? null : wallet.getBudgets().get(month);
            overRation = budget != null && budget.remaining(wallet.expensesFor(month, game.ledger().getZone())).signum() < 0;
            String name = wallet == null ? "New pouch" : wallet.getName();
            String figure = wallet == null ? "Plant one here" : Theme.peso(wallet.getBalance());
            sign(name, 22, 124);
            sign(figure, 26, 150);
            getAccessibleContext().setAccessibleName(name + ", " + figure + (overRation ? ", over this month's ration" : ""));
            addActionListener(e -> {
                if (wallet != null) game.select(wallet);
                game.walk(wallet == null ? Place.NEW_POUCH : Place.INSPECT);
            });
        }

        private void sign(String text, int size, int y) {
            JLabel label = Theme.centered(Theme.label(text, size, Theme.INK));
            label.setBounds(16, y, 204, 28);
            add(label);
        }

        @Override protected void paintComponent(Graphics g) {
            int middle = getWidth() / 2;
            Theme.box(g, 8, 0, getWidth() - 16, SOIL, Scenery.SOIL, Scenery.SOIL_DARK, Scenery.SOIL_DARK);
            for (int y = 16, row = 0; y < SOIL - 12; y += 12, row++) { // Loose crumbs, so it reads as earth and not planks.
                for (int x = 20 + row * 28 % 44; x < getWidth() - 32; x += 44) {
                    g.setColor(row % 3 == 1 ? Scenery.SOIL_LIGHT : Scenery.SOIL_DARK);
                    g.fillRect(x, y, row % 2 == 0 ? 12 : 8, 4);
                }
            }
            if (wallet == null) {
                Sprites.draw(g, Sprites.get("seeds"), middle - 32, 24, 4);
            } else {
                int growth = growth(wallet);
                int hop = growth == 3 && (game.tick() + getX() / 40) % 30 < 2 ? 4 : 0;
                String crop = growth == 0 ? "soil" : "crop-" + growth;
                for (int x = middle - 92; x <= middle + 28; x += 60) Sprites.draw(g, Sprites.get(crop), x, 30 - hop, 4);
            }
            g.setColor(Theme.INK);
            g.fillRect(middle - 6, SOIL - 4, 12, 16);
            boolean lit = getModel().isRollover() || isFocusOwner();
            Theme.box(g, 0, SOIL + 4, getWidth(), getHeight() - SOIL - 4, lit ? Theme.COIN : Theme.PARCHMENT);
            if (wallet != null) {
                Theme.box(g, 0, SOIL - 30, 42, 42, Theme.PARCHMENT);
                Sprites.draw(g, Sprites.get(wallet.getType().name()), 5, SOIL - 25, 2);
            }
            if (overRation) {
                Theme.box(g, getWidth() - 106, 4, 106, 30, Theme.RED);
                g.setFont(Theme.font(20));
                g.setColor(Theme.CREAM);
                Theme.crisp(g);
                g.drawString("Over ration", getWidth() - 95, 26);
            }
            if (isFocusOwner()) {
                g.setColor(Theme.TURNIP);
                g.drawRect(8, SOIL + 12, getWidth() - 17, getHeight() - SOIL - 21);
                g.drawRect(9, SOIL + 13, getWidth() - 19, getHeight() - SOIL - 23);
            }
        }
    }
}
