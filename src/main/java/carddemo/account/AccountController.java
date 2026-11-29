package carddemo.account;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AccountController {
    public record Pair(AccountViewService.Account account, AccountViewService.Customer customer) {}
    public record UpdateRequest(Pair original, Pair updated) {}

    private final AccountViewService service;
    private final AccountUpdateService updater;
    public AccountController(AccountViewService service, AccountUpdateService updater) {
        this.service = service; this.updater = updater;
    }

    @PutMapping("/api/accounts/{id}")
    public ResponseEntity<Map<String, String>> update(@PathVariable String id, @RequestBody UpdateRequest r) {
        if (!id.strip().matches("\\d{1,11}") || Long.parseLong(id.strip()) != r.updated().account().acctId()
                || r.original().account().acctId() != r.updated().account().acctId())
            return ResponseEntity.badRequest().body(Map.of("status", "INVALID", "message", "Account id mismatch"));
        var res = updater.update(r.original().account(), r.original().customer(), r.updated().account(), r.updated().customer());
        int status = switch (res.status()) {
            case UPDATED -> 200;
            case NO_CHANGE -> 200;
            case INVALID -> 400;
            case CHANGED_BY_OTHER -> 409;
            case NOT_FOUND -> 404;
            case UNABLE_TO_UPDATE -> 503;
        };
        return ResponseEntity.status(status).body(Map.of("status", res.status().name(), "message", res.message()));
    }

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
