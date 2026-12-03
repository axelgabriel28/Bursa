import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import javax.swing.Icon;

/** Original pixel art, drawn as text: one character per pixel, coloured by {@link #PALETTE}. */
final class Sprites {
    private static final Map<Character, Integer> PALETTE = Map.ofEntries(
            Map.entry('k', 0x3B2433), Map.entry('w', 0xFFF6E6), Map.entry('c', 0xEBCFB9),
            Map.entry('p', 0xC94F8C), Map.entry('q', 0xF09CC0), Map.entry('d', 0x8F2F66),
            Map.entry('g', 0x5DB04A), Map.entry('G', 0x2F7A3B), Map.entry('l', 0xA9E070),
            Map.entry('s', 0x8A5638), Map.entry('S', 0x5E3626),
            Map.entry('n', 0xD9A35F), Map.entry('b', 0xA9683C), Map.entry('B', 0x6E3F2A),
            Map.entry('y', 0xFFD24A), Map.entry('Y', 0xC98A1B),
            Map.entry('r', 0xD9534A), Map.entry('R', 0x99302F),
            Map.entry('u', 0x8ED0EE), Map.entry('U', 0x2F6C9E),
            Map.entry('o', 0xFBEFD0), Map.entry('O', 0xE2C68F),
            Map.entry('a', 0xC9CCD6), Map.entry('A', 0x7C7A8C));

    private static final Map<String, BufferedImage> ART = new HashMap<>();

    private Sprites() { }

    static BufferedImage get(String name) {
        BufferedImage image = ART.get(name);
        if (image == null) throw new IllegalArgumentException("No sprite named " + name);
        return image;
    }

    /** A sprite enlarged by a whole number, so every pixel stays square. */
    static Icon icon(String name, int scale) {
        BufferedImage image = get(name);
        return new Icon() {
            @Override public int getIconWidth() { return image.getWidth() * scale; }
            @Override public int getIconHeight() { return image.getHeight() * scale; }
            @Override public void paintIcon(Component c, Graphics g, int x, int y) { draw(g, image, x, y, scale); }
        };
    }

    static void draw(Graphics g, BufferedImage image, int x, int y, int scale) {
        ((Graphics2D) g).setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(image, x, y, image.getWidth() * scale, image.getHeight() * scale, null);
    }

    private static void add(String name, String... rows) {
        BufferedImage image = new BufferedImage(rows[0].length(), rows.length, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows.length; y++) {
            if (rows[y].length() != image.getWidth()) {
                throw new IllegalStateException(name + " row " + y + " is " + rows[y].length() + " wide");
            }
            for (int x = 0; x < image.getWidth(); x++) {
                char pixel = rows[y].charAt(x);
                if (pixel != '.') image.setRGB(x, y, 0xFF000000 | PALETTE.get(pixel));
            }
        }
        ART.put(name, image);
    }

    static {
        String[] sprout = {
                "......kk....kk......",
                ".....kllk..kllk.....",
                ".....klggkkgglk.....",
                "......kgggggGk......",
                ".......kgGGgk.......",
                ".....kkkkGGkkkk.....",
                "...kkppppGGppppkk...",
                "..kqqppppppppppppk..",
                ".kqqpppppppppppppdk.",
                ".kqppppppppppppppdk.",
                ".kqpppwwwwwwwwpppdk.",
                ".kppwwwwwwwwwwwwpdk.",
                ".kwwwwkkwwwwkkwwwck.",
                ".kwwwwkkwwwwkkwwwck.",
                ".kwqqwwwwwwwwwwqqck.",
                "..kwwwwwkwwkwwwwck..",
                "..kcwwwwwkkwwwwcck..",
                "...kcwwwwwwwwwcck...",
                "....kkcwwwwwcckk....",
                "......kkcccckk......",
                "......kBkkkkBk......",
                "......kkk..kkk......"};
        add("sprout", sprout);
        sprout[12] = ".kwwwwwwwwwwwwwwwck.";
        add("sprout-blink", sprout);

        add("soil",
                "................", "................", "................", "................",
                "................", "................", "................", "................",
                "................", "................", "................", "................",
                "................", "......SSSS......", "....SSssssSS....", "...SSSSSSSSSS...");
        add("crop-1",
                "................", "................", "................", "................",
                "................", "................", "................", "................",
                "....kk....kk....",
                "...kllk..kllk...",
                "...kglgkkglgk...",
                "....kggggggk....",
                ".....kkGGkk.....",
                "......kGGk......",
                "....SSkGGkSS....",
                "...SSSSSSSSSS...");
        add("crop-2",
                "................", "................", "................",
                ".......kk.......",
                "......kllk......",
                "..kk..klgk..kk..",
                ".kllk.kggk.kllk.",
                ".klggkkggkkgglk.",
                "..kgggkggkgggk..",
                "...kgggggggGk...",
                "....kkgGGgkk....",
                "......kGGk......",
                ".....kkGGkk.....",
                "....kqppppdk....",
                "...Skqppppdks...".replace('s', 'S'),
                "...SSSSSSSSSS...");
        add("crop-3",
                "....kk.kk.kk....",
                "...kllkllkllk...",
                "...klgkggkglk...",
                "....kggggggk....",
                ".....kgGGgk.....",
                "...kkkkGGkkkk...",
                "..kqqppGGpppdk..",
                ".kqqpppppppppdk.",
                ".kqppppppppppdk.",
                ".kppwwwwwwwwpdk.",
                ".kwwwwwwwwwwwck.",
                "..kwwwwwwwwwck..",
                "...kkwwwwwckk...",
                "..SSSkkcckkSSS..",
                "...SSSSSSSSSS...");

        add("coin",
                "...kkkk...",
                ".kkyyyykk.",
                ".kywyyyYk.",
                "kywyYYyyYk",
                "kyyyYyyyYk",
                "kyyyYyyyYk",
                "kyyyYYyyYk",
                ".kyyyyyYk.",
                ".kkYYYYkk.",
                "...kkkk...");
        add("satchel",
                "................",
                ".....kkkkkk.....",
                "....kBkkkkBk....",
                "....kBk..kBk....",
                "...kkkkkkkkkk...",
                "..knnnnnnnnnnk..",
                ".knbbbbbbbbbbbk.",
                ".knbbbbbbbbbbbk.",
                ".kbbbbkyykbbbbk.",
                ".kkkkkkyykkkkkk.",
                ".kbbbbkyykbbbBk.",
                ".kbbbbbkkbbbbBk.",
                ".kbbbbbbbbbbbBk.",
                ".kBBBBBBBBBBBBk.",
                "..kkkkkkkkkkkk..",
                "................");
        add("seeds",
                "..kkkkkkkkkkkk..",
                "..koooooooooOk..",
                "..kkkkkkkkkkkk..",
                "..koooooooooOk..",
                "..koogGoGgooOk..",
                "..koooggggooOk..",
                "..koookGGkooOk..",
                "..kookqppdkoOk..",
                "..kookpppdkoOk..",
                "..kookwwwckoOk..",
                "..koookwckooOk..",
                "..kooookkoooOk..",
                "..koooooooooOk..",
                "..kOOOOOOOOOOk..",
                "..kkkkkkkkkkkk..",
                "................");
        add("journal",
                "................",
                "..kkkkkkkkkkk...",
                ".kUuuuuuuuuuuk..",
                ".kUuuuuuuuuuuk..",
                ".kUuooooooouuk..",
                ".kUuokkkkkouuk..",
                ".kUuooooooouuk..",
                ".kUuokkkooouuk..",
                ".kUuooooooouuk..",
                ".kUuuuuuuuuuuk..",
                ".kUuuuyyuuuuuk..",
                ".kUuuuyyuuuuuk..",
                ".kUuuuuuuuuuuk..",
                ".kkoooooooooOk..",
                "..kkkkkkkkkkkk..",
                "................");
        add("cart",
                "................",
                "................",
                "................",
                ".....kkkkkk.....",
                "....kyyyyyyk....",
                "...kyyYyyYyyk...",
                ".kkkkkkkkkkkkkk.",
                ".knnnnnnnnnnnbk.",
                ".kbbbbbbbbbbbBk.",
                "..kbbbbbbbbbBk..",
                "..kBBBBBBBBBBk..",
                "..kkkkkkkkkkkk..",
                "..kaak....kaak..",
                "..kaAk....kaAk..",
                "...kk......kk...",
                "................");
        add("lens",
                "....kkkkk.......",
                "..kkaaaaakk.....",
                ".kaauuuuuaak....",
                ".kauwwuuuuak....",
                "kauwwuuuuuuak...",
                "kauwuuuuuuuak...",
                "kauuuuuuuuuak...",
                "kauuuuuuuuuak...",
                ".kauuuuuuuak....",
                ".kaauuuuuaak....",
                "..kkaaaaakkk....",
                "....kkkkkkbbk...",
                "..........kbbk..",
                "...........kbbk.",
                "............kkk.",
                "................");
        add("bread",
                "................",
                "................",
                "....kkkkkkkk....",
                "..kknnnnnnnnkk..",
                ".knnbnnnbnnnbnk.",
                ".knbnnnbnnnbnnk.",
                ".knnnnnnnnnnnbk.",
                ".kbbbbbbbbbbbbk.",
                "..koooooooooOk..",
                "..koooooooooOk..",
                "..koooooooooOk..",
                "..kOOOOOOOOOOk..",
                "..kkkkkkkkkkkk..",
                "................",
                "................",
                "................");
        add("board",
                ".kkkkkkkkkkkkkk.",
                ".knnnnnnnnnnnnk.",
                ".knkkkkkkkkkknk.",
                ".knkooorroooknk.",
                ".knkooorroooknk.",
                ".knkooorroooknk.",
                ".knkooorroooknk.",
                ".knkooooooooknk.",
                ".knkooorroooknk.",
                ".knkooooooooknk.",
                ".knkkkkkkkkkknk.",
                ".kbbbbbbbbbbbbk.",
                ".kkkkkkkkkkkkkk.",
                "...kBk....kBk...",
                "...kBk....kBk...",
                "...kkk....kkk...");
        add("basket",
                "................",
                "....kk....kk....",
                "...kggk..kggk...",
                "..kkkgkkkkgkkk..",
                "..kqppdkkqppdk..",
                ".kqppppkkppppdk.",
                ".kwwwwckkwwwwck.",
                "kkkkkkkkkkkkkkkk",
                "knnbnnbnnbnnbnnk",
                "kkkkkkkkkkkkkkkk",
                ".kbnnbnnbnnbnbk.",
                ".knbbnbbnbbnbbk.",
                "..kbnnbnnbnnbk..",
                "..kBBBBBBBBBBk..",
                "...kkkkkkkkkk...",
                "................");
        add("hammer",
                "................",
                "...kkkkkkkk.....",
                "..kaaaaaaaakk...",
                "..kaaaaaaaaaak..",
                "..kAAAAAAAAkkk..",
                "...kkkknnkkk....",
                "......knnk......",
                "......knbk......",
                "......knbk......",
                "......knbk......",
                "......knbk......",
                "......knbk......",
                "......knbk......",
                "......kBBk......",
                "......kkkk......",
                "................");
        add("moon",
                "................",
                "......kkkkk.....",
                "....kkyyyk......",
                "...kyyyyk.......",
                "..kyyyyk........",
                "..kyyyyk....k...",
                ".kyyyyk....kwk..",
                ".kyyyyk.....k...",
                ".kyyyyyk........",
                ".kyyyyyykk...kk.",
                "..kyyyyyyykkkyk.",
                "..kYyyyyyyyyyyk.",
                "...kYYyyyyyyYk..",
                "....kkYYYYYkk...",
                "......kkkkk.....",
                "................");
        add("PERSONAL",
                "................",
                ".....kk..kk.....",
                "....krrkkrrk....",
                ".....krrrrk.....",
                "......kyyk......",
                ".....krrrrk.....",
                "...kkrrrrrrkk...",
                "..krrrrrrrrrrk..",
                ".krwrrrrrrrrrRk.",
                ".krwrrryyrrrrRk.",
                ".krrrryyyyrrrRk.",
                ".krrrrryyrrrrRk.",
                ".krrrrrrrrrrrRk.",
                "..kRrrrrrrrRRk..",
                "...kkkkkkkkkk...",
                "................");
        add("ORGANIZATION",
                "..kk............",
                "..kBkkkkkkkkkk..",
                "..kBkggggggggk..",
                "..kBkglllggggk..",
                "..kBkggwwwwggk..",
                "..kBkggwGGwggk..",
                "..kBkggwwwwggk..",
                "..kBkgggggggGk..",
                "..kBkGGGGGGGGk..",
                "..kBkkkkkkkkkk..",
                "..kBk...........",
                "..kBk...........",
                "..kBk...........",
                "..kBk...........",
                "..kkk...........",
                "................");
        add("SAVINGS",
                "................",
                "....kkkkkkkk....",
                "....kbnnnnbk....",
                "....kkkkkkkk....",
                "...kwuuuuuuuk...",
                "..kwuuuuuuuuuk..",
                "..kwuuuuuuuuuk..",
                "..kwuyyuuuyyuk..",
                "..kwyyyyuyyyyk..",
                "..kwyYYyyYYyyk..",
                "..kwyyyyyyyyyk..",
                "..kwyYYyyyYYyk..",
                "..kyyyyyyyyyYk..",
                "...kYYYYYYYYk...",
                "....kkkkkkkk....",
                "................");
        add("E_WALLET",
                "...kkkkkkkkkk...",
                "...kAAAAAAAAk...",
                "...kAkkkkkkAk...",
                "...kAuuuuuuAk...",
                "...kAuwuuuuAk...",
                "...kAuuyyuuAk...",
                "...kAuyYYyuAk...",
                "...kAuyYYyuAk...",
                "...kAuuyyuuAk...",
                "...kAuuuuuuAk...",
                "...kAUUUUUUAk...",
                "...kAkkkkkkAk...",
                "...kAAAwwAAAk...",
                "...kAAAAAAAAk...",
                "...kkkkkkkkkk...",
                "................");
    }
}
