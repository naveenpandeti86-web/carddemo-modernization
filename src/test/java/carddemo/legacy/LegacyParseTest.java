package carddemo.legacy;

import static org.junit.jupiter.api.Assertions.*;

import carddemo.legacy.LegacyRecords.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Parses the real CardDemo sample files (no database needed). */
class LegacyParseTest {
    static final Path DIR = Paths.get("src/test/resources/legacy");

    @Test void rowCounts() throws Exception {
        assertEquals(50, LegacyLoader.read(DIR, "acctdata.txt", Account::parse).size());
        assertEquals(50, LegacyLoader.read(DIR, "carddata.txt", Card::parse).size());
        assertEquals(50, LegacyLoader.read(DIR, "cardxref.txt", Xref::parse).size());
        assertEquals(50, LegacyLoader.read(DIR, "custdata.txt", Customer::parse).size());
        assertEquals(50, LegacyLoader.read(DIR, "tcatbal.txt", CategoryBalance::parse).size());
        assertEquals(51, LegacyLoader.read(DIR, "discgrp.txt", DisclosureGroup::parse).size());
        assertEquals(7, LegacyLoader.read(DIR, "trantype.txt", TransactionType::parse).size());
        assertEquals(18, LegacyLoader.read(DIR, "trancatg.txt", TransactionCategory::parse).size());
        assertEquals(300, LegacyLoader.read(DIR, "dailytran.txt", Tran::parse).size());
    }

    @Test void firstAccount() throws Exception {
        Account a = LegacyLoader.read(DIR, "acctdata.txt", Account::parse).get(0);
        assertEquals(1, a.id());
        assertEquals(new BigDecimal("194.00"), a.currBal());
        assertEquals(new BigDecimal("2020.00"), a.creditLimit());
        assertEquals(LocalDate.of(2014, 11, 20), a.openDate());
        // Characterization of the upstream data: the group id sits in the ADDR-ZIP slot in every sample row.
        assertEquals("A000000000", a.addrZip());
        assertNull(a.groupId());
    }

    @Test void firstDailyTran() throws Exception {
        Tran t = LegacyLoader.read(DIR, "dailytran.txt", Tran::parse).get(0);
        assertEquals("0000000000683580", t.id());
        assertEquals(new BigDecimal("504.77"), t.amount());
        assertEquals("Abshire-Lowe", t.merchantName());
        assertEquals("4859452612877065", t.cardNum());
        assertEquals(LocalDateTime.of(2022, 6, 10, 19, 27, 53), t.origTs());
        assertNull(t.procTs());
    }

    @Test void leadingZerosSurvive() throws Exception {
        List<Customer> all = LegacyLoader.read(DIR, "custdata.txt", Customer::parse);
        assertTrue(all.stream().allMatch(c -> c.ssn().length() == 9));
        assertTrue(LegacyLoader.read(DIR, "carddata.txt", Card::parse).stream().allMatch(c -> c.cvv().length() == 3));
    }

    @Test void overlongRecordRejected() {
        assertThrows(IllegalArgumentException.class, () -> Xref.parse("x".repeat(51)));
    }
}
