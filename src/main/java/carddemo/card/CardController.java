package carddemo.card;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CardController {
    private final CardViewService service;
    public CardController(CardViewService service) { this.service = service; }

    @GetMapping("/api/cards/{cardNum}")
    public ResponseEntity<?> view(@PathVariable String cardNum, @RequestParam(required = false) String acctId) {
        var v = service.view(acctId, cardNum);
        return switch (v.status()) {
            case OK -> ResponseEntity.ok(v.card());
            case NO_INPUT, ACCT_REQUIRED, ACCT_INVALID, CARD_REQUIRED, CARD_INVALID ->
                    ResponseEntity.badRequest().body(Map.of("message", v.status().message));
            case UNABLE_TO_READ -> ResponseEntity.status(503).body(Map.of("message", v.status().message));
            case NOT_FOUND -> ResponseEntity.status(404).body(Map.of("message", v.status().message));
        };
    }
}
