package carddemo.card;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Port of COCRDLIC: browse CARDDAT in card-number order, 7 rows per page, optional acct id (11 digits)
 * and card number (16 digits) filters, forward/backward paging. Read-only; no CVV/expiry exposed
 * (the BMS list screen shows acct, card, status only). Messages are from memory of the COBOL; check them.
 * Paging is keyset-based (the COBOL keeps first/last keys in the COMMAREA).
 */
@Service
public class CardListService {
    public static final int PAGE_SIZE = 7;

    public enum Status {
        OK(null),
        ACCT_INVALID("ACCOUNT FILTER,IF SUPPLIED MUST BE A 11 DIGIT NUMBER"),
        CARD_INVALID("CARD ID FILTER,IF SUPPLIED MUST BE A 16 DIGIT NUMBER"),
        NO_RECORDS("No records found for this search condition."),
        UNABLE_TO_READ("Error reading Card Data File");
        public final String message;
        Status(String m) { this.message = m; }
    }

    public record Row(String cardNum, long acctId, String activeStatus) {}
    public record Page(Status status, List<Row> rows, boolean hasNext, boolean hasPrev) {
        static Page fail(Status s) { return new Page(s, List.of(), false, false); }
    }

    private final JdbcTemplate jdbc;
    public CardListService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** @param after last card number of the previous page (forward); @param before first card number of the next page (backward). */
    public Page list(String rawAcct, String rawCard, String after, String before) {
        String acct = rawAcct == null ? "" : rawAcct.strip();
        String card = rawCard == null ? "" : rawCard.strip();
        boolean acctSet = !(acct.isEmpty() || acct.matches("0+"));
        boolean cardSet = !(card.isEmpty() || card.matches("0+"));
        if (acctSet && !acct.matches("\\d{1,11}")) return Page.fail(Status.ACCT_INVALID);
        if (cardSet && !card.matches("\\d{16}")) return Page.fail(Status.CARD_INVALID);

        boolean back = before != null && !before.isBlank();
        String cursor = back ? before.strip() : (after == null || after.isBlank() ? null : after.strip());

        StringBuilder sql = new StringBuilder("select card_num, acct_id, active_status from card where true");
        List<Object> args = new ArrayList<>();
        if (acctSet) { sql.append(" and acct_id = ?"); args.add(Long.parseLong(acct)); }
        if (cardSet) { sql.append(" and card_num = ?"); args.add(card); }
        if (cursor != null) { sql.append(back ? " and card_num < ?" : " and card_num > ?"); args.add(cursor); }
        sql.append(" order by card_num ").append(back ? "desc" : "asc").append(" limit ").append(PAGE_SIZE + 1);
        try {
            List<Row> rows = jdbc.query(sql.toString(),
                    (rs, i) -> new Row(rs.getString("card_num"), rs.getLong("acct_id"), rs.getString("active_status")),
                    args.toArray());
            boolean more = rows.size() > PAGE_SIZE;
            if (more) rows = new ArrayList<>(rows.subList(0, PAGE_SIZE));
            if (back) Collections.reverse(rows);
            if (rows.isEmpty() && cursor == null) return Page.fail(Status.NO_RECORDS);
            boolean hasNext = back ? cursor != null : more;
            boolean hasPrev = back ? more : cursor != null;
            return new Page(Status.OK, rows, hasNext, hasPrev);
        } catch (DataAccessException e) {
            return Page.fail(Status.UNABLE_TO_READ);
        }
    }
}
