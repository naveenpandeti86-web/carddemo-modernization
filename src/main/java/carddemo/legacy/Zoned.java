package carddemo.legacy;

import java.math.BigDecimal;
import java.math.BigInteger;

/** Decodes COBOL zoned-decimal (PIC S9(n)V99 DISPLAY) with signed overpunch, as found in the ASCII sample data. */
public final class Zoned {
    private Zoned() {}

    private static final String POS = "{ABCDEFGHI";
    private static final String NEG = "}JKLMNOPQR";

    /** @param field raw field text, last char may be overpunched sign digit */
    public static BigDecimal decode(String field, int scale) {
        if (field == null) throw new IllegalArgumentException("Zoned field is null");
        String s = field.trim();
        if (s.isEmpty()) throw new IllegalArgumentException("Zoned field is blank");
        for (int i = 0; i < s.length() - 1; i++) {
            if (!Character.isDigit(s.charAt(i))) throw new IllegalArgumentException("Bad zoned field: " + field);
        }
        char last = s.charAt(s.length() - 1);
        boolean neg = false;
        int digit;
        int p = POS.indexOf(last), n = NEG.indexOf(last);
        if (p >= 0) digit = p;
        else if (n >= 0) { digit = n; neg = true; }
        else if (Character.isDigit(last)) digit = last - '0'; // unsigned / plain
        else throw new IllegalArgumentException("Bad zoned field: " + field);
        BigInteger v = new BigInteger(s.substring(0, s.length() - 1) + digit);
        if (neg) v = v.negate();
        return new BigDecimal(v, scale);
    }
}
