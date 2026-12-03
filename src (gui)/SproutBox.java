import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTextArea;

/** Sprout's dialogue box. Words appear a few letters at a time while animation is on. */
@SuppressWarnings("serial")
final class SproutBox extends JPanel {
    private final BursaGui game;
    private final JTextArea words = Theme.text("", 22, Theme.INK);
    private String message = "";
    private int shown;

    SproutBox(BursaGui game) {
        super(new BorderLayout(14, 0));
        this.game = game;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 18));
        JComponent portrait = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                Theme.box(g, 0, 0, getWidth(), getHeight(), new Color(0x9ADBF0));
                boolean blink = game.tick() % 34 < 2;
                int hop = shown < message.length() && game.tick() % 4 < 2 ? 3 : 0;
                Sprites.draw(g, Sprites.get(blink ? "sprout-blink" : "sprout"), 6, 6 - hop, 3);
            }
        };
        portrait.setPreferredSize(new Dimension(72, 78));
        JPanel speech = Theme.clear(new BorderLayout());
        speech.add(Theme.label("Sprout", 22, Theme.TURNIP), BorderLayout.NORTH);
        speech.add(words, BorderLayout.CENTER);
        add(portrait, BorderLayout.WEST);
        add(speech, BorderLayout.CENTER);
        setPreferredSize(new Dimension(100, 98));
    }

    void say(String text) {
        message = text;
        shown = game.moving() ? 0 : text.length();
        words.setText(text.substring(0, shown));
    }

    void tick() {
        if (shown >= message.length()) return;
        shown = Math.min(message.length(), shown + 6);
        words.setText(message.substring(0, shown));
        game.play(Sound.talk(message.charAt(shown - 1)));
    }

    @Override protected void paintComponent(Graphics g) { Theme.box(g, 0, 0, getWidth(), getHeight(), Theme.PARCHMENT); }
}
