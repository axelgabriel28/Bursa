import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/** A question that must be answered before play goes on. */
final class GameDialog {
    private static final int WIDTH = 560;

    private GameDialog() { }

    /** Returns the index of the chosen answer. The last choice is the safe one: it has the focus, and Esc picks it. */
    static int ask(Component parent, String title, String message, JComponent extra, String... choices) {
        JDialog dialog = new JDialog(parent == null ? null : SwingUtilities.getWindowAncestor(parent), title,
                JDialog.ModalityType.APPLICATION_MODAL);
        int[] answer = {choices.length - 1};
        JTextArea heading = Theme.text(title, 30, Theme.TURNIP);
        JTextArea words = Theme.text(message, 22, Theme.INK);
        heading.setSize(WIDTH, Short.MAX_VALUE); // A fixed width first, so packing knows how many lines they wrap to.
        words.setSize(WIDTH, Short.MAX_VALUE);
        JPanel middle = Theme.clear(new BorderLayout(0, 10));
        middle.add(words, BorderLayout.CENTER);
        if (extra != null) middle.add(extra, BorderLayout.SOUTH);
        JPanel buttons = Theme.clear(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        for (int i = 0; i < choices.length; i++) {
            int index = i;
            buttons.add(new Theme.Button("answer-" + i, choices[i], i == choices.length - 1 ? Theme.LEAF : Theme.WOOD, () -> {
                answer[0] = index;
                dialog.dispose();
            }));
        }
        JPanel card = Theme.framed(Theme.PARCHMENT, new BorderLayout(0, 14), 22);
        card.setOpaque(true);
        card.add(heading, BorderLayout.NORTH);
        card.add(middle, BorderLayout.CENTER);
        card.add(buttons, BorderLayout.SOUTH);
        card.registerKeyboardAction(e -> dialog.dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        JButton safe = (JButton) buttons.getComponent(choices.length - 1);
        dialog.addWindowListener(new WindowAdapter() {
            @Override public void windowOpened(WindowEvent e) { safe.requestFocusInWindow(); }
        });
        dialog.setUndecorated(true);
        dialog.setContentPane(card);
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
        return answer[0];
    }
}
