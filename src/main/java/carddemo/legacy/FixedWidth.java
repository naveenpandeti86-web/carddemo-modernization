package carddemo.legacy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Sequential reader over one fixed-width COBOL record. Fields are consumed in copybook order;
 * {@link #end()} verifies the whole record length was accounted for (fillers included).
 */
public final class FixedWidth {
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSSSSS");

    private final String line;
    private final int recordLength;
    private int pos;

    /** Tolerates CR/LF and trailing spaces trimmed by editors (lines shorter than the record are padded). */
    public FixedWidth(String raw, int recordLength) {
        String s = raw.replace("\r", "").replace("\n", "");
        if (s.length() > recordLength) {
            throw new IllegalArgumentException("Record is " + s.length() + " chars, expected at most " + recordLength);
        }
        this.line = s + " ".repeat(recordLength - s.length());
        this.recordLength = recordLength;
    }

    private String raw(int n) {
        if (pos + n > recordLength) throw new IllegalStateException("Layout exceeds record length " + recordLength);
        String f = line.substring(pos, pos + n);
        pos += n;
        return f;
    }

    public void skip(int n) { raw(n); }

    /** Trimmed text; null when blank. */
    public String str(int n) {
        String f = raw(n).trim();
        return f.isEmpty() ? null : f;
    }

    /** PIC 9(n) as long. */
    public long num(int n) { return Long.parseLong(raw(n).trim()); }

    /** PIC S9(n)V9(scale) with signed overpunch; n is the total digit count. */
    public BigDecimal dec(int n, int scale) { return Zoned.decode(raw(n), scale); }

    /** PIC X(10) holding yyyy-MM-dd; null when blank. */
    public LocalDate date() {
        String f = raw(10).trim();
        return f.isEmpty() ? null : LocalDate.parse(f);
    }

    /** PIC X(26) holding yyyy-MM-dd HH:mm:ss.SSSSSS; null when blank. */
    public LocalDateTime timestamp() {
        String f = raw(26).trim();
        return f.isEmpty() ? null : LocalDateTime.parse(f, TS);
    }

    /** Fails if the layout did not cover the whole record. */
    public void end() {
        if (pos != recordLength) throw new IllegalStateException("Layout covers " + pos + " of " + recordLength + " chars");
    }
}
