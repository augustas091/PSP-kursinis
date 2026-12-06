package lt.gameshelf.api;

import java.util.Map;
import lt.gameshelf.storage.GameRepository;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SessionController {
    private final GameRepository repo;
    public SessionController(GameRepository repo) { this.repo = repo; }

    @GetMapping("/api/session")
    public Map<String, Object> session(Authentication auth) { return repo.userDetails(auth.getName()); }
}
