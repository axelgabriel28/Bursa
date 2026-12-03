/** One rule for wallet names, goal names, and categories. */
final class Text {
    private Text() { }

    /** Returns the trimmed text. Any alphabet or symbol is fine, but something must be visible. */
    static String required(String text, String what) {
        String clean = text == null ? "" : text.trim();
        if (clean.matches("(?s).*\\p{Cc}.*")) throw new IllegalArgumentException(what + " cannot contain tabs or control characters.");
        if (!clean.matches("(?s).*[\\p{L}\\p{N}\\p{P}\\p{S}].*")) throw new IllegalArgumentException(what + " is required.");
        return clean;
    }
}
