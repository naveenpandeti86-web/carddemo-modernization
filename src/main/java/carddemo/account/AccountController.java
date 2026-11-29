package carddemo.account;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountController {
    private final AccountViewService service;
    public AccountController(AccountViewService service) { this.service = service; }

    @GetMapping("/api/accounts/{id}")
    public ResponseEntity<?> view(@PathVariable String id) {
        var v = service.view(id);
        return switch (v.status()) {
            case OK -> ResponseEntity.ok(v);
            case ID_REQUIRED, ID_INVALID -> ResponseEntity.badRequest().body(Map.of("message", v.status().message));
            case UNABLE_TO_READ -> ResponseEntity.status(503).body(Map.of("message", v.status().message));
            default -> ResponseEntity.status(404).body(Map.of("message", v.status().message));
        };
    }
}
