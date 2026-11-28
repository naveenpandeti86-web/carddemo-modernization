package carddemo.auth;

import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SignOnController {
    public record SignOnRequest(String userId, String password) {}

    @Configuration
    static class Config {
        @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
    }

    private final SignOnService service;
    public SignOnController(SignOnService service) { this.service = service; }

    @PostMapping("/api/signon")
    public ResponseEntity<Map<String, String>> signOn(@RequestBody SignOnRequest req) {
        var o = service.signOn(req.userId(), req.password());
        if (!o.ok()) {
            int status = switch (o) {
                case ID_REQUIRED, PWD_REQUIRED -> 400;
                case UNABLE_TO_VERIFY -> 503;
                default -> 401;
            };
            return ResponseEntity.status(status).body(Map.of("message", o.message));
        }
        boolean admin = o == SignOnService.Outcome.OK_ADMIN;
        return ResponseEntity.ok(Map.of("userType", admin ? "A" : "U", "redirect", admin ? "ADMIN_MENU" : "MAIN_MENU"));
    }
}
