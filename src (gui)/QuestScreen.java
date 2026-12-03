import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.IntStream;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextField;

@SuppressWarnings("serial")
final class QuestScreen extends Screen {
    private final Wallet wallet;

    QuestScreen(BursaGui game) {
        super(game, Place.QUESTS);
        wallet = game.selected();
        JTextField name = Theme.field("name", "");
        JTextField amount = Theme.field("amount", "");
        put(0, 0, 2, "Pouch", pouch(true));
        put(0, 1, 2, "New quest", name);
        put(0, 2, 2, "Target (PHP)", amount);
        first = name;
        submit("Add quest", Place.QUESTS, () -> {
            game.ledger().addSavingsGoal(wallet.getId(), name.getText(), amount(amount));
            return new BursaGui.News(Sound.QUEST, "Quest pinned to the board as number " + wallet.getSavingsGoals().size() + ".");
        });
        List<JPanel> rows = IntStream.range(0, wallet.getSavingsGoals().size()).mapToObj(this::row).toList();
        listBeside(list("Quests for " + wallet.getName(), "No quests yet. Add one and its turnip starts growing.", rows));
    }

    private JPanel row(int index) {
        int last = wallet.getSavingsGoals().size() - 1;
        SavingsGoal goal = wallet.getSavingsGoals().get(index);
        BigDecimal saved = wallet.goalAllocations().get(index);
        String figure = goal.isReached(saved) ? "Reached! " + Theme.peso(goal.getTarget())
                : Theme.peso(saved) + " of " + Theme.peso(goal.getTarget()) + " (" + goal.progressPercent(saved) + "%)";
        JPanel row = Theme.clear(new BorderLayout(0, 6));
        row.add(Theme.row((index + 1) + ". " + goal.getName(), figure,
                new Theme.Bar(share(saved, goal.getTarget()), Theme.LEAF)), BorderLayout.CENTER);
        JPanel tools = Theme.clear(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        if (index > 0) tools.add(tool("up-" + index, "Up", goal, () -> reorder(index, index - 1)));
        if (index < last) tools.add(tool("down-" + index, "Down", goal, () -> reorder(index, index + 1)));
        tools.add(tool("remove-" + index, "Remove", goal, () -> {
            if (game.ask(Sound.ASK, "Remove this quest?", goal.getName() + "\nThe coins stay in the pouch.", null,
                    "Remove quest", "Keep it") != 0) return null;
            game.ledger().removeSavingsGoal(wallet.getId(), index);
            return new BursaGui.News(Sound.UPROOT, goal.getName() + " was taken off the board.");
        }));
        row.add(tools, BorderLayout.SOUTH);
        return row;
    }

    private BursaGui.News reorder(int from, int to) {
        String name = wallet.getSavingsGoals().get(from).getName();
        game.ledger().moveSavingsGoal(wallet.getId(), from, to);
        return new BursaGui.News(Sound.SHUFFLE, name + " is now quest " + (to + 1) + ".");
    }

    private JButton tool(String id, String text, SavingsGoal goal, BursaGui.Deed deed) {
        JButton button = new Theme.Button(id, text, Theme.PARCHMENT, () -> game.act(this, Place.QUESTS, deed));
        button.getAccessibleContext().setAccessibleName(text + " " + goal.getName());
        return button;
    }
}
