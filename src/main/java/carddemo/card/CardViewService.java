package carddemo.card;

import java.time.LocalDate;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Port of COCRDSLC: validate acct id (11) and card number (16), read CARDDAT by card number,
 * require it to belong to the account. Read-only. CVV is deliberately not exposed (not on the BMS screen either).
 * Messages are from memory of the COBOL; check against the real source.
 */
@Service
public class CardViewService {
    public enum Status {
        OK(null),
        NO_INPUT("No input received"),
        ACCT_REQUIRED("Account number not provided"),
        ACCT_INVALID("Account Number if supplied must be a 11 digit Number"),
        CARD_REQUIRED("Card number not provided"),
        CARD_INVALID("Card number if supplied must be a 16 digit Number"),
        NOT_FOUND("Did not find cards for this search condition"),
        UNABLE_TO_READ("Error reading Card Data File");
        public final String message;
        Status(String m) { this.message = m; }
    }

    public record Card(String cardNum, long acctId, String embossedName, int expiryMonth, int expiryYear,
                       String activeStatus) {}
    public record View(Status status, Card card) {
        static View fail(Status s) { return new View(s, null); }
    }

    private final JdbcTemplate jdbc;
    public CardViewService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public View view(String rawAcct, String rawCard) {
        String acct = rawAcct == null ? "" : rawAcct.strip();
        String card = rawCard == null ? "" : rawCard.strip();
        boolean acctBlank = acct.isEmpty() || acct.matches("0+");
        boolean cardBlank = card.isEmpty() || card.matches("0+");
        if (acctBlank && cardBlank) return View.fail(Status.NO_INPUT);
        // COBOL edits acct then card; first message wins
        if (acctBlank) return View.fail(Status.ACCT_REQUIRED);
        if (!acct.matches("\\d{1,11}")) return View.fail(Status.ACCT_INVALID);
        if (cardBlank) return View.fail(Status.CARD_REQUIRED);
        if (!card.matches("\\d{16}")) return View.fail(Status.CARD_INVALID);
        long acctId = Long.parseLong(acct);
        try {
            List<Card> r = jdbc.query("select * from card where card_num = ? and acct_id = ?", (rs, i) -> {
                LocalDate exp = rs.getDate("expiration_date") == null ? null : rs.getDate("expiration_date").toLocalDate();
                return new Card(rs.getString("card_num"), rs.getLong("acct_id"), rs.getString("embossed_name"),
                        exp == null ? 0 : exp.getMonthValue(), exp == null ? 0 : exp.getYear(),
                        rs.getString("active_status"));
            }, card, acctId);
            return r.isEmpty() ? View.fail(Status.NOT_FOUND) : new View(Status.OK, r.get(0));
        } catch (DataAccessException e) {
            return View.fail(Status.UNABLE_TO_READ);
        }
    }
}
