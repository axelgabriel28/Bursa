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

    /** Parses typed input: plain digits, commas only between thousands (so "99,50" is not read as 9950). */
    static BigDecimal parse(String text) {
        if (!text.matches("([0-9]+|[1-9][0-9]{0,2}(,[0-9]{3})+)([.][0-9]+)?|[.][0-9]+")) {
            throw new IllegalArgumentException("Enter a number such as 250, 99.50, or 1,000.");
        }
        return positive(new BigDecimal(text.replace(",", "")));
    }
}
