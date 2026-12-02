import java.math.BigDecimal;
import java.math.RoundingMode;

final class Money {
    private Money() { }

    static BigDecimal amount(BigDecimal value) {
        if (value == null) throw new IllegalArgumentException("Amount is required.");
        try {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Use at most two decimal places.");
        }
    }

    static final BigDecimal MAX = new BigDecimal("999999999.99");

    static BigDecimal positive(BigDecimal value) {
        BigDecimal result = amount(value);
        if (result.signum() <= 0) throw new IllegalArgumentException("Amount must be positive.");
        if (result.compareTo(MAX) > 0) throw new IllegalArgumentException("Amount cannot exceed PHP 999,999,999.99.");
        return result;
    }

    /** Parses typed input: plain digits with optional commas, no scientific notation. */
    static BigDecimal parse(String text) {
        String plain = text.replace(",", "");
        if (!plain.matches("[0-9]+(\\.[0-9]+)?|\\.[0-9]+")) {
            throw new IllegalArgumentException("Enter a number such as 250 or 99.50.");
        }
        return positive(new BigDecimal(plain));
    }
}
