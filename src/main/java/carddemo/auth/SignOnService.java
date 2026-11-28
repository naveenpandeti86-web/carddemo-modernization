package carddemo.auth;

import java.util.List;
import java.util.Locale;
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
        WRONG_PWD("Wrong Password. Try again ...");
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
        String id = norm(userId), pwd = norm(password);
        if (id.isEmpty()) return Outcome.ID_REQUIRED;
        if (pwd.isEmpty()) return Outcome.PWD_REQUIRED;

        List<String[]> rows = jdbc.query(
                "select pwd, usr_type from sec_user where upper(usr_id) = ?",
                (rs, i) -> new String[] {rs.getString(1), rs.getString(2)}, id);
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

    private static String norm(String s) { return s == null ? "" : s.trim().toUpperCase(Locale.ROOT); }
}
