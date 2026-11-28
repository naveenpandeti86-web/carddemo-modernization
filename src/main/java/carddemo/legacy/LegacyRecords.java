package carddemo.legacy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Typed views of the CardDemo fixed-width sample files. Layouts follow app/cpy/*.cpy in
 * aws-samples/aws-mainframe-modernization-carddemo; each parser ends with a length check against the record size.
 */
public final class LegacyRecords {
    private LegacyRecords() {}

    /** CVACT01Y, 300 bytes. */
    public record Account(long id, String activeStatus, BigDecimal currBal, BigDecimal creditLimit,
                          BigDecimal cashCreditLimit, LocalDate openDate, LocalDate expirationDate,
                          LocalDate reissueDate, BigDecimal currCycCredit, BigDecimal currCycDebit,
                          String addrZip, String groupId) {
        public static Account parse(String line) {
            FixedWidth r = new FixedWidth(line, 300);
            Account a = new Account(r.num(11), r.str(1), r.dec(12, 2), r.dec(12, 2), r.dec(12, 2),
                    r.date(), r.date(), r.date(), r.dec(12, 2), r.dec(12, 2), r.str(10), r.str(10));
            r.skip(178);
            r.end();
            return a;
        }
    }

    /** CVACT02Y, 150 bytes. CVV and card number are kept as text so leading zeros survive. */
    public record Card(String cardNum, long acctId, String cvv, String embossedName, LocalDate expirationDate,
                       String activeStatus) {
        public static Card parse(String line) {
            FixedWidth r = new FixedWidth(line, 150);
            Card c = new Card(r.str(16), r.num(11), r.str(3), r.str(50), r.date(), r.str(1));
            r.skip(59);
            r.end();
            return c;
        }
    }

    /** CVACT03Y, 50 bytes. */
    public record Xref(String cardNum, long custId, long acctId) {
        public static Xref parse(String line) {
            FixedWidth r = new FixedWidth(line, 50);
            Xref x = new Xref(r.str(16), r.num(9), r.num(11));
            r.skip(14);
            r.end();
            return x;
        }
    }

    /** CVCUS01Y, 500 bytes. SSN is kept as text so leading zeros survive. */
    public record Customer(long id, String firstName, String middleName, String lastName, String addr1,
                           String addr2, String addr3, String stateCd, String countryCd, String zip,
                           String phone1, String phone2, String ssn, String govtIssuedId, LocalDate dob,
                           String eftAccountId, String priCardHolder, int ficoScore) {
        public static Customer parse(String line) {
            FixedWidth r = new FixedWidth(line, 500);
            Customer c = new Customer(r.num(9), r.str(25), r.str(25), r.str(25), r.str(50), r.str(50), r.str(50),
                    r.str(2), r.str(3), r.str(10), r.str(15), r.str(15), r.str(9), r.str(20), r.date(),
                    r.str(10), r.str(1), (int) r.num(3));
            r.skip(168);
            r.end();
            return c;
        }
    }

    /** CVTRA01Y, 50 bytes. */
    public record CategoryBalance(long acctId, String typeCd, int catCd, BigDecimal balance) {
        public static CategoryBalance parse(String line) {
            FixedWidth r = new FixedWidth(line, 50);
            CategoryBalance b = new CategoryBalance(r.num(11), r.str(2), (int) r.num(4), r.dec(11, 2));
            r.skip(22);
            r.end();
            return b;
        }
    }

    /** CVTRA02Y, 50 bytes. */
    public record DisclosureGroup(String groupId, String typeCd, int catCd, BigDecimal intRate) {
        public static DisclosureGroup parse(String line) {
            FixedWidth r = new FixedWidth(line, 50);
            DisclosureGroup d = new DisclosureGroup(r.str(10), r.str(2), (int) r.num(4), r.dec(6, 2));
            r.skip(28);
            r.end();
            return d;
        }
    }

    /** CVTRA03Y, 60 bytes. */
    public record TransactionType(String type, String description) {
        public static TransactionType parse(String line) {
            FixedWidth r = new FixedWidth(line, 60);
            TransactionType t = new TransactionType(r.str(2), r.str(50));
            r.skip(8);
            r.end();
            return t;
        }
    }

    /** CVTRA04Y, 60 bytes. */
    public record TransactionCategory(String typeCd, int catCd, String description) {
        public static TransactionCategory parse(String line) {
            FixedWidth r = new FixedWidth(line, 60);
            TransactionCategory t = new TransactionCategory(r.str(2), (int) r.num(4), r.str(50));
            r.skip(4);
            r.end();
            return t;
        }
    }

    /** CVTRA05Y (TRANSACT) and CVTRA06Y (DALYTRAN) share one 350-byte layout. */
    public record Tran(String id, String typeCd, int catCd, String source, String description, BigDecimal amount,
                       long merchantId, String merchantName, String merchantCity, String merchantZip,
                       String cardNum, LocalDateTime origTs, LocalDateTime procTs) {
        public static Tran parse(String line) {
            FixedWidth r = new FixedWidth(line, 350);
            Tran t = new Tran(r.str(16), r.str(2), (int) r.num(4), r.str(10), r.str(100), r.dec(11, 2),
                    r.num(9), r.str(50), r.str(50), r.str(10), r.str(16), r.timestamp(), r.timestamp());
            r.skip(20);
            r.end();
            return t;
        }
    }
}
