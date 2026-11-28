package carddemo.legacy;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ZonedTest {
    @Test void positiveZero() { assertEquals(new BigDecimal("0.00"), Zoned.decode("00000000000{", 2)); }
    @Test void sampleAccountBalance() { assertEquals(new BigDecimal("194.00"), Zoned.decode("00000001940{", 2)); }
    @Test void positiveDigit() { assertEquals(new BigDecimal("0.01"), Zoned.decode("00000000000A", 2)); }
    @Test void negative() { assertEquals(new BigDecimal("-12.34"), Zoned.decode("00000000123M", 2)); }
    @Test void negativeZeroDigit() { assertEquals(new BigDecimal("-5.00"), Zoned.decode("0000000050}", 2)); }
    @Test void nullField() { assertThrows(IllegalArgumentException.class, () -> Zoned.decode(null, 2)); }
    @Test void blankField() { assertThrows(IllegalArgumentException.class, () -> Zoned.decode("   ", 2)); }
    @Test void badPrefix() { assertThrows(IllegalArgumentException.class, () -> Zoned.decode("-12{", 2)); }
    @Test void badChar() { assertThrows(IllegalArgumentException.class, () -> Zoned.decode("0000000000Z", 2)); }
}
