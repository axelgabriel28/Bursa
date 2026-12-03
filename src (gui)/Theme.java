import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.AbstractBorder;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicToggleButtonUI;
import javax.swing.text.StyleContext;

/** Colours, font, and pixel-framed widgets shared by every screen. */
final class Theme {
    static final Color INK = new Color(0x3B2433);
    static final Color CREAM = new Color(0xFFF6E6);
    static final Color PARCHMENT = new Color(0xFBEFD0);
    static final Color PARCHMENT_SHADE = new Color(0xE2C68F);
    static final Color FIELD = new Color(0xFFFCF3);
    static final Color WOOD = new Color(0x8F5733);
    static final Color LEAF = new Color(0x2F7A3B);
    static final Color TURNIP = new Color(0xA93A72);
    static final Color RED = new Color(0xA8302F);
    static final Color COIN = new Color(0xFFD24A);
    static final Color MUTED = new Color(0x6E4A3C);
    private static final int EDGE = 3;
    private static final String FAMILY = loadFont();

    static {
        // Scroll bars inside combo box popups are created by Swing, so they can only be themed here.
        UIManager.put("ScrollBarUI", PixelScrollBarUI.class.getName());
        UIManager.put(PixelScrollBarUI.class.getName(), PixelScrollBarUI.class);
        UIManager.put("ScrollBar.width", 18);
        UIManager.put("ComboBox.background", FIELD);
        UIManager.put("ComboBox.noActionOnKeyNavigation", true); // Arrow keys browse, and Enter chooses.
        UIManager.put("ToolTip.background", PARCHMENT);
        UIManager.put("ToolTip.foreground", INK);
        UIManager.put("ToolTip.font", font(18));
        UIManager.put("ToolTip.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(INK, 2), BorderFactory.createEmptyBorder(4, 8, 4, 8)));
    }

    private Theme() { }

    private static String loadFont() {
        try (InputStream file = Theme.class.getResourceAsStream("/fonts/Jersey15-Regular.ttf")) {
            if (file == null) return Font.DIALOG;
            Font font = Font.createFont(Font.TRUETYPE_FONT, file);
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
            return font.getFamily();
        } catch (IOException | FontFormatException e) {
            return Font.DIALOG; // The game stays usable with a plain font.
        }
    }

    /** StyleContext adds fallback fonts, so names in other scripts still display. */
    static Font font(int size) { return StyleContext.getDefaultStyleContext().getFont(FAMILY, Font.PLAIN, size); }

    static String peso(BigDecimal amount) { return String.format(Locale.ROOT, "PHP %,.2f", amount); }

    /** A chunky frame: ink outline with stepped corners, lit from above. */
    static void box(Graphics g, int x, int y, int w, int h, Color fill, Color light, Color shade) {
        int e = EDGE;
        g.setColor(INK);
        g.fillRect(x + e, y, w - 2 * e, h);
        g.fillRect(x, y + e, w, h - 2 * e);
        g.setColor(fill);
        g.fillRect(x + e, y + e, w - 2 * e, h - 2 * e);
        g.setColor(light);
        g.fillRect(x + e, y + e, w - 2 * e, e);
        g.setColor(shade);
        g.fillRect(x + e, y + h - 2 * e, w - 2 * e, e);
        g.setColor(INK);
        for (int cx : new int[] {x + e, x + w - 2 * e}) {
            for (int cy : new int[] {y + e, y + h - 2 * e}) g.fillRect(cx, cy, e, e);
        }
    }

    static void box(Graphics g, int x, int y, int w, int h, Color fill) {
        box(g, x, y, w, h, fill, mix(fill, Color.WHITE, 0.35), mix(fill, INK, 0.3));
    }

    static Color mix(Color a, Color b, double share) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * share),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * share),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * share));
    }

    static JPanel clear(LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    /** A framed panel of one colour. */
    static JPanel framed(Color fill, LayoutManager layout, int padding) {
        JPanel panel = new JPanel(layout) {
            private static final long serialVersionUID = 1L;
            @Override protected void paintComponent(Graphics g) { box(g, 0, 0, getWidth(), getHeight(), fill); }
        };
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));
        return panel;
    }

    /** Labels show user-typed names, so Swing's HTML rendering is always off. */
    static JLabel label(String text, int size, Color color) {
        JLabel label = new JLabel();
        label.putClientProperty("html.disable", Boolean.TRUE);
        label.setText(text);
        label.setFont(font(size));
        label.setForeground(color);
        return label;
    }

    /** Wrapping read-only text. */
    static JTextArea text(String text, int size, Color color) {
        JTextArea area = new JTextArea(text);
        area.setFont(font(size));
        area.setForeground(color);
        area.setOpaque(false);
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(null);
        return area;
    }

    static JTextField field(String name, String text) { return dress(new JTextField(text), name); }
    static JPasswordField password(String name) { return dress(new JPasswordField(), name); }

    private static <T extends JTextField> T dress(T field, String name) {
        field.setName(name);
        field.setFont(font(24));
        field.setColumns(8);
        field.setBackground(FIELD);
        field.setForeground(INK);
        field.setCaretColor(INK);
        field.setSelectionColor(COIN);
        field.setSelectedTextColor(INK);
        field.setBorder(new FieldBorder());
        repaintOnFocus(field);
        return field;
    }

    private static void repaintOnFocus(JComponent component) {
        component.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { component.repaint(); }
            @Override public void focusLost(FocusEvent e) { component.repaint(); }
        });
    }

    /** An ink line that turns into a thicker turnip-pink one while the field has the keyboard. */
    private static final class FieldBorder extends AbstractBorder {
        private static final long serialVersionUID = 1L;
        @Override public Insets getBorderInsets(Component c, Insets insets) {
            insets.set(7, 12, 8, 12);
            return insets;
        }
        @Override public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            g.setColor(c.isFocusOwner() ? TURNIP : INK);
            for (int i = 0; i < (c.isFocusOwner() ? EDGE + 1 : EDGE); i++) g.drawRect(x + i, y + i, w - 1 - 2 * i, h - 1 - 2 * i);
        }
    }

    /** Paints the box behind any button; focus shows as a bright inner line, selection as a coin. */
    private static void paintButton(AbstractButton b, Graphics g, Color fill) {
        boolean down = b.getModel().isArmed() && b.getModel().isPressed();
        Color face = mix(fill, INK, down ? 0.25 : b.getModel().isRollover() ? 0.12 : 0); // Darker keeps the text readable.
        Color light = mix(face, Color.WHITE, 0.35);
        Color shade = mix(face, INK, 0.3);
        box(g, 0, 0, b.getWidth(), b.getHeight(), face, down ? shade : light, down ? light : shade);
        if (b.isFocusOwner()) {
            g.setColor(b.getForeground());
            g.drawRect(6, 6, b.getWidth() - 13, b.getHeight() - 13);
            g.drawRect(7, 7, b.getWidth() - 15, b.getHeight() - 15);
        }
    }

    private static void dress(AbstractButton b, String name, Color text) {
        b.putClientProperty("html.disable", Boolean.TRUE);
        b.setName(name);
        b.setFont(font(22));
        b.setForeground(text);
        b.setOpaque(false);
        b.setContentAreaFilled(false);
        b.setBorderPainted(true);
        b.setFocusPainted(false);
        b.setRolloverEnabled(true);
        b.setIconTextGap(8);
        b.setBorder(BorderFactory.createEmptyBorder(9, 18, 11, 18));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        // Enter presses the focused button instead of the screen's default one.
        b.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "pressed");
        b.getInputMap().put(KeyStroke.getKeyStroke("released ENTER"), "released");
    }

    static class Button extends JButton {
        private static final long serialVersionUID = 1L;
        private final Color fill;

        Button(String name, String text, Color fill, Runnable action) {
            this.fill = fill;
            setUI(new BasicButtonUI());
            dress(this, name, fill == PARCHMENT ? INK : CREAM);
            setText(text);
            addActionListener(e -> action.run());
        }

        @Override protected void paintComponent(Graphics g) {
            paintButton(this, g, isSelected() ? COIN : fill);
            super.paintComponent(g);
        }
    }

    /** One choice of several; the chosen one is filled and carries a coin, so colour is not the only cue. */
    static final class Choice extends JToggleButton {
        private static final long serialVersionUID = 1L;

        Choice(String name, String text, Icon icon) {
            setUI(new BasicToggleButtonUI());
            dress(this, name, INK);
            setText(text);
            setIcon(icon);
        }

        @Override protected void paintComponent(Graphics g) {
            paintButton(this, g, isSelected() ? COIN : PARCHMENT);
            super.paintComponent(g);
            if (isSelected()) Sprites.draw(g, Sprites.get("coin"), getWidth() - 25, 5, 2);
        }
    }

    /** A progress bar; the numbers it stands for are always written beside it. */
    static final class Bar extends JComponent {
        private static final long serialVersionUID = 1L;
        private final double share;
        private final Color color;

        Bar(double share, Color color) {
            this.share = Math.max(0, Math.min(1, share));
            this.color = color;
            setPreferredSize(new Dimension(80, 18));
        }

        @Override protected void paintComponent(Graphics g) {
            box(g, 0, 0, getWidth(), getHeight(), PARCHMENT_SHADE, mix(PARCHMENT_SHADE, INK, 0.25), PARCHMENT_SHADE);
            int width = (int) Math.round((getWidth() - 2 * EDGE) * share);
            if (width <= 0) return;
            g.setColor(color);
            g.fillRect(EDGE, EDGE, width, getHeight() - 2 * EDGE);
            g.setColor(mix(color, Color.WHITE, 0.4));
            g.fillRect(EDGE, EDGE, width, EDGE);
        }
    }

    static <T> JComboBox<T> combo(String name, List<T> items, Function<T, String> words) {
        JComboBox<T> combo = new JComboBox<>() {
            private static final long serialVersionUID = 1L;
            @Override public Dimension getPreferredSize() { return new Dimension(180, 46); } // Long names must not widen it.
        };
        items.forEach(combo::addItem);
        combo.setUI(new BasicComboBoxUI() {
            @Override protected JButton createArrowButton() {
                JButton arrow = new Button("arrow", "", WOOD, () -> { }) {
                    private static final long serialVersionUID = 1L;
                    @Override protected void paintComponent(Graphics g) {
                        super.paintComponent(g);
                        g.setColor(CREAM);
                        for (int i = 0; i < 4; i++) g.fillRect(getWidth() / 2 - 12 + i * 3, getHeight() / 2 - 6 + i * 3, 24 - i * 6, 3);
                    }
                };
                arrow.setFocusable(false);
                return arrow;
            }
        });
        combo.setName(name);
        combo.setFont(font(24));
        combo.setBackground(FIELD);
        combo.setForeground(INK);
        combo.setBorder(BorderFactory.createLineBorder(INK, EDGE));
        combo.setMaximumRowCount(8);
        combo.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                    boolean selected, boolean focused) {
                putClientProperty("html.disable", Boolean.TRUE);
                @SuppressWarnings("unchecked") T item = (T) value;
                super.getListCellRendererComponent(list, item == null ? "" : words.apply(item), index, selected, false);
                setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
                return this;
            }
        });
        repaintOnFocus(combo);
        if (combo.getUI().getAccessibleChild(combo, 0) instanceof javax.swing.plaf.basic.ComboPopup popup) {
            popup.getList().setSelectionBackground(COIN);
            popup.getList().setSelectionForeground(INK);
            popup.getList().setBackground(FIELD);
            ((JComponent) popup).setBorder(BorderFactory.createLineBorder(INK, EDGE));
        }
        return combo;
    }

    /** A vertical list that always takes the scroll pane's width, so long names shorten instead of overflowing. */
    static final class Column extends JPanel implements Scrollable {
        private static final long serialVersionUID = 1L;

        Column(LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle view, int orientation, int direction) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle view, int orientation, int direction) { return view.height - 24; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    static JScrollPane scroll(Component content) {
        JScrollPane scroll = new JScrollPane(content,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        return scroll;
    }

    /** Name on the left, figure on the right, optional bar below. */
    static JPanel row(String name, String figure, Bar bar) {
        JPanel row = clear(new BorderLayout(12, 2));
        row.add(label(name, 22, INK), BorderLayout.CENTER);
        row.add(label(figure, 20, MUTED), BorderLayout.EAST);
        if (bar != null) row.add(bar, BorderLayout.SOUTH);
        return row;
    }

    static JLabel centered(JLabel label) {
        label.setHorizontalAlignment(SwingConstants.CENTER);
        return label;
    }

    static void crisp(Graphics g) {
        ((Graphics2D) g).setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    public static final class PixelScrollBarUI extends BasicScrollBarUI {
        public static ComponentUI createUI(JComponent c) { return new PixelScrollBarUI(); }

        @Override protected JButton createDecreaseButton(int orientation) { return none(); }
        @Override protected JButton createIncreaseButton(int orientation) { return none(); }

        private static JButton none() {
            JButton button = new JButton();
            button.setPreferredSize(new Dimension());
            return button;
        }

        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            g.setColor(PARCHMENT_SHADE);
            g.fillRect(r.x, r.y, r.width, r.height);
        }

        @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            box(g, r.x, r.y, r.width, r.height, isDragging ? mix(WOOD, Color.WHITE, 0.15) : WOOD);
        }
    }
}
