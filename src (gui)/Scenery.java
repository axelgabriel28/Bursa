import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.Random;

/** The farm behind every screen, painted small and enlarged so all pixels share one grid. */
final class Scenery {
    static final int PIXEL = 4;
    private static final Color SKY = new Color(0x86CDEB);
    private static final Color HAZE = new Color(0xE6F6DC);
    private static final Color GRASS = new Color(0x8CCB5E);
    private static final Color GRASS_DARK = new Color(0x6FB24C);
    private static final Color GRASS_LIGHT = new Color(0xA6DC74);
    static final Color SOIL = new Color(0x8A5638);
    static final Color SOIL_DARK = new Color(0x6E4029);
    static final Color SOIL_LIGHT = new Color(0xA46B47);
    private static final Color FENCE = new Color(0xE8C58C);

    private BufferedImage backdrop;
    private BufferedImage frame;
    private boolean titleBackdrop;

    void paint(Graphics g, int width, int height, int tick, boolean title) {
        int w = width / PIXEL + 1;
        int h = height / PIXEL + 1;
        if (backdrop == null || backdrop.getWidth() != w || backdrop.getHeight() != h || titleBackdrop != title) {
            backdrop = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            frame = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            titleBackdrop = title;
            Graphics2D still = backdrop.createGraphics();
            paintStill(still, w, h, title);
            still.dispose();
        }
        Graphics2D moving = frame.createGraphics();
        moving.setComposite(AlphaComposite.Src);
        moving.drawImage(backdrop, 0, 0, null);
        moving.setComposite(AlphaComposite.SrcOver);
        for (int i = 0; i < 4; i++) {
            int lap = w + 40;
            cloud(moving, Math.floorMod(tick / (5 + i) + i * lap / 4, lap) - 34, 5 + (i * 11) % (title ? 34 : 16), i % 2 == 0);
        }
        if (title) paintTitle(moving, w, h, tick);
        moving.dispose();
        Sprites.draw(g, frame, 0, 0, PIXEL);
    }

    private static int horizon(int h, boolean title) { return title ? h * 56 / 100 : 36; }

    private static void paintStill(Graphics2D g, int w, int h, boolean title) {
        int horizon = horizon(h, title);
        for (int y = 0; y < horizon; y++) { // Flat bands, like a limited palette.
            g.setColor(Theme.mix(SKY, HAZE, Math.min(1, (y * 7 / horizon) / 6.0)));
            g.fillRect(0, y, w, 1);
        }
        int sun = title ? w * 4 / 5 : w * 5 / 8; // On the farm, the middle of the sky is free of signs.
        int barn = title ? w / 10 : w * 3 / 8;
        disc(g, sun, title ? 24 : 15, 13, new Color(0xFFF3B8));
        disc(g, sun, title ? 24 : 15, 9, Theme.COIN);
        for (int x = 0; x < w; x++) {
            int far = horizon - 11 - (int) (6 * Math.sin(x / 23.0) + 3 * Math.sin(x / 9.0 + 1));
            g.setColor(new Color(0xB4DF9A));
            g.fillRect(x, far, 1, horizon - far);
            int near = horizon - 4 - (int) (4 * Math.sin(x / 31.0 + 2));
            g.setColor(GRASS_DARK);
            g.fillRect(x, near, 1, horizon - near);
        }
        for (int i = 0; i < w / 24 + 1; i++) {
            if (i * 24 > barn - 20 && i * 24 < barn + 34) continue;
            tree(g, i * 24 + (i * 7) % 11, horizon + 1, 6 + (i * 5) % 3);
        }
        barn(g, barn, horizon + 2);

        Random random = new Random(12); // Fixed seed: the same meadow on every visit.
        g.setColor(GRASS);
        g.fillRect(0, horizon, w, h - horizon);
        for (int i = 0; i < w * (h - horizon) / 90; i++) {
            int x = random.nextInt(w);
            int y = horizon + 9 + random.nextInt(Math.max(1, h - horizon - 9));
            switch (random.nextInt(6)) {
                case 0 -> flower(g, x, y, new Color[] {new Color(0xF09CC0), Theme.COIN, Theme.CREAM}[random.nextInt(3)]);
                case 1 -> {
                    g.setColor(GRASS_LIGHT);
                    g.fillRect(x, y, 5, 1);
                    g.fillRect(x + 1, y + 1, 5, 1);
                }
                default -> {
                    g.setColor(GRASS_DARK);
                    g.fillRect(x, y, 1, 2);
                    g.fillRect(x + 2, y, 1, 2);
                    g.fillRect(x + 1, y + 1, 1, 1);
                }
            }
        }
        for (int x = 2; x < w; x += 12) {
            g.setColor(Theme.INK);
            g.fillRect(x, horizon + 1, 12, 4);
            g.fillRect(x - 1, horizon - 2, 5, 11);
            g.setColor(FENCE);
            g.fillRect(x + 4, horizon + 2, 7, 2);
            g.fillRect(x, horizon - 1, 3, 9);
        }
        if (title) {
            for (int y = horizon + 16; y < h; y += 18) {
                g.setColor(SOIL);
                g.fillRect(0, y, w, 12);
                g.setColor(SOIL_LIGHT);
                g.fillRect(0, y, w, 2);
                g.setColor(SOIL_DARK);
                g.fillRect(0, y + 10, w, 2);
                for (int x = (y * 5) % 9; x < w; x += 9) g.fillRect(x, y + 5, 3, 1);
            }
        }
    }

    private static void paintTitle(Graphics2D g, int w, int h, int tick) {
        int horizon = horizon(h, true);
        for (int row = 0; horizon + 16 + row * 18 < h; row++) {
            for (int i = 0; i < w / 22 + 1; i++) {
                String crop = (i * 3 + row) % 5 == 0 ? "crop-2" : (i + row * 2) % 7 == 3 ? "crop-1" : "crop-3";
                int hop = crop.equals("crop-3") && (tick + i * 5 + row * 9) % 40 < 2 ? 2 : 0;
                g.drawImage(Sprites.get(crop), i * 22 + row * 9 % 22 - 6, horizon + 6 + row * 18 - hop, null);
            }
        }
        logo(g, w / 2, Math.max(8, h / 12));
    }

    /** Letters coloured like turnips: pink shoulders, cream below, a leaf on top. */
    private static void logo(Graphics2D g, int center, int top) {
        Font font = Theme.font(62);
        g.setFont(font);
        String word = "BURSA";
        int spacing = 5;
        int x = center - (g.getFontMetrics().stringWidth(word) + spacing * (word.length() - 1)) / 2;
        int baseline = top + 46;
        for (char c : word.toCharArray()) {
            Shape letter = font.createGlyphVector(g.getFontRenderContext(), String.valueOf(c)).getOutline(x, baseline);
            g.setColor(Theme.INK);
            for (int dx = -3; dx <= 3; dx++) {
                for (int dy = -4; dy <= 5; dy++) {
                    g.translate(dx, dy);
                    g.fill(letter);
                    g.translate(-dx, -dy);
                }
            }
            java.awt.Rectangle box = letter.getBounds();
            Shape clip = g.getClip();
            g.setColor(new Color(0xC94F8C));
            g.fill(letter);
            g.clipRect(box.x, box.y + box.height * 11 / 20, box.width + 1, box.height);
            g.setColor(Theme.CREAM);
            g.fill(letter);
            g.setClip(clip);
            g.clipRect(box.x, box.y, box.width + 1, 2);
            g.setColor(new Color(0xF09CC0));
            g.fill(letter);
            g.setClip(clip);
            leaf(g, box.x + box.width / 2, box.y - 2);
            x += g.getFontMetrics().charWidth(c) + spacing;
        }
    }

    private static void leaf(Graphics2D g, int x, int y) {
        g.setColor(Theme.INK);
        g.fillRect(x - 5, y - 6, 4, 4);
        g.fillRect(x + 1, y - 6, 4, 4);
        g.fillRect(x - 3, y - 4, 6, 4);
        g.setColor(new Color(0x5DB04A));
        g.fillRect(x - 4, y - 5, 2, 2);
        g.fillRect(x + 2, y - 5, 2, 2);
        g.fillRect(x - 2, y - 3, 4, 1);
        g.fillRect(x - 1, y - 2, 2, 3);
    }

    private static void disc(Graphics2D g, int x, int y, int r, Color color) {
        g.setColor(color);
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.sqrt(r * r - dy * dy);
            g.fillRect(x - half, y + dy, half * 2 + 1, 1);
        }
    }

    private static void cloud(Graphics2D g, int x, int y, boolean big) {
        int s = big ? 8 : 6;
        for (int[] puff : new int[][] {{s, 5, s - 2}, {2 * s, 3, s - 1}, {3 * s, 5, s - 3}}) {
            disc(g, x + puff[0], y + puff[1] + 1, puff[2] / 2 + 1, new Color(0xCFE8F0));
        }
        for (int[] puff : new int[][] {{s, 5, s - 2}, {2 * s, 3, s - 1}, {3 * s, 5, s - 3}}) {
            disc(g, x + puff[0], y + puff[1], puff[2] / 2 + 1, Color.WHITE);
        }
        g.fillRect(x + s - 3, y + 5, 2 * s + 5, 4);
    }

    private static void tree(Graphics2D g, int x, int ground, int r) {
        g.setColor(Theme.INK);
        g.fillRect(x - 2, ground - 8, 5, 9);
        disc(g, x, ground - 8 - r, r + 1, Theme.INK);
        g.setColor(new Color(0x6E3F2A));
        g.fillRect(x - 1, ground - 8, 3, 8);
        disc(g, x, ground - 8 - r, r, new Color(0x3E8E47));
        disc(g, x - 1, ground - 9 - r, r - 2, new Color(0x5DB04A));
        disc(g, x - 2, ground - 10 - r, r - 5, new Color(0x8FD568));
    }

    private static void barn(Graphics2D g, int x, int ground) {
        g.setColor(Theme.INK);
        g.fillRect(x - 1, ground - 17, 28, 18);
        g.setColor(new Color(0xC9473F));
        g.fillRect(x, ground - 16, 26, 16);
        g.setColor(new Color(0xA8302F));
        for (int i = 4; i < 26; i += 5) g.fillRect(x + i, ground - 16, 1, 16);
        Polygon roof = new Polygon(new int[] {x - 4, x + 4, x + 13, x + 22, x + 30},
                new int[] {ground - 15, ground - 24, ground - 30, ground - 24, ground - 15}, 5);
        g.setColor(new Color(0x6E3F2A));
        g.fillPolygon(roof);
        g.setColor(Theme.INK);
        g.drawPolygon(roof);
        g.fillRect(x + 9, ground - 24, 9, 7);
        g.setColor(Theme.COIN);
        g.fillRect(x + 10, ground - 23, 7, 5);
        g.setColor(Theme.INK);
        g.fillRect(x + 7, ground - 12, 13, 12);
        g.setColor(Theme.CREAM);
        g.fillRect(x + 8, ground - 11, 11, 11);
        g.setColor(new Color(0xA8302F));
        g.fillRect(x + 9, ground - 10, 9, 10);
        g.setColor(Theme.CREAM);
        for (int i = 0; i < 9; i++) {
            g.fillRect(x + 9 + i, ground - 10 + i, 1, 1);
            g.fillRect(x + 17 - i, ground - 10 + i, 1, 1);
        }
    }

    private static void flower(Graphics2D g, int x, int y, Color petals) {
        g.setColor(petals);
        g.fillRect(x - 1, y, 3, 1);
        g.fillRect(x, y - 1, 1, 3);
        g.setColor(new Color(0xC98A1B));
        g.fillRect(x, y, 1, 1);
    }
}
