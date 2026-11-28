package carddemo.auth;

import java.util.List;
import java.util.Locale;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Port of COSGN00C: uppercase id/password, read USRSEC, compare, route by user type. */
@Service
public class SignOnService {
    public enum Outcome {
        OK_ADMIN(null), OK_USER(null),
        ID_REQUIRED("Please enter User ID ..."),
        PWD_REQUIRED("Please enter Password ..."),
        NOT_FOUND("User not found. Try again ..."),
        WRONG_PWD("Wrong Password. Try again ..."),
        UNABLE_TO_VERIFY("Unable to verify the User ...");
        public final String message;
        Outcome(String m) { this.message = m; }
        public boolean ok() { return message == null; }
    }

    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;

    public SignOnService(JdbcTemplate jdbc, PasswordEncoder encoder) {
        this.jdbc = jdbc;
        this.encoder = encoder;
    }

    public Outcome signOn(String userId, String password) {
        // COBOL: blank check on the full input, then MOVE UPPER-CASE(..) into X(08) (truncates, space-padded)
        if (blank(userId)) return Outcome.ID_REQUIRED;
        if (blank(password)) return Outcome.PWD_REQUIRED;
        String id = field8(userId), pwd = field8(password);

        List<String[]> rows;
        try {
            rows = jdbc.query(
                    "select pwd, usr_type from sec_user where upper(usr_id) = ?",
                    (rs, i) -> new String[] {rs.getString(1), rs.getString(2)}, id);
        } catch (DataAccessException e) {          // CICS RESP other than 0/13
            return Outcome.UNABLE_TO_VERIFY;
        }
        if (rows.isEmpty()) return Outcome.NOT_FOUND;

        String stored = rows.get(0)[0].trim();
        boolean match;
        if (stored.startsWith("$2")) {
            match = encoder.matches(pwd, stored);
        } else {                                   // legacy plaintext row: accept once, rehash
            match = stored.toUpperCase(Locale.ROOT).equals(pwd);
            if (match) jdbc.update("update sec_user set pwd = ? where upper(usr_id) = ?", encoder.encode(pwd), id);
        }
        if (!match) return Outcome.WRONG_PWD;
        return "A".equals(rows.get(0)[1].trim()) ? Outcome.OK_ADMIN : Outcome.OK_USER;
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }

    /** MOVE FUNCTION UPPER-CASE(s) TO PIC X(08): truncate to 8; trailing spaces are padding. */
    private static String field8(String s) {
        String u = s.toUpperCase(Locale.ROOT);
        if (u.length() > 8) u = u.substring(0, 8);
        return u.stripTrailing();
    }
}
