package lt.gameshelf.api;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lt.gameshelf.domain.Models.*;
import lt.gameshelf.service.OrderService;
import lt.gameshelf.service.TenantAccessService;
import lt.gameshelf.storage.GameRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tenants/{tenant}")
public class GameController {
    private final GameRepository repo;
    private final OrderService orders;
    private final TenantAccessService access;

    public GameController(GameRepository repo, OrderService orders, TenantAccessService access) {
        this.repo = repo;
        this.orders = orders;
        this.access = access;
    }

    private void check(long tenant, Authentication auth) {
        access.requireMember(tenant, auth);
        if (!repo.tenantExists(tenant)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "TENANT_NOT_FOUND", "Parduotuvė nerasta");
        }
    }

    @GetMapping("/games")
    public List<Game> games(@PathVariable long tenant, Authentication auth) {
        check(tenant, auth);
        return repo.games(tenant);
    }

    @GetMapping("/buyers")
    public List<Buyer> buyers(@PathVariable long tenant, Authentication auth) {
        check(tenant, auth);
        return repo.buyers(tenant);
    }

    @GetMapping("/orders")
    public List<Map<String, Object>> list(@PathVariable long tenant, Authentication auth) {
        check(tenant, auth);
        return repo.orders(tenant);
    }

    @GetMapping("/orders/{id}")
    public Map<String, Object> details(@PathVariable long tenant, @PathVariable long id, Authentication auth) {
        check(tenant, auth);
        Map<String, Object> result = new LinkedHashMap<>(repo.order(tenant, id));
        result.put("items", repo.orderLines(tenant, id));
        return result;
    }

    @PostMapping("/orders")
    public OrderResult checkout(@PathVariable long tenant, @RequestBody OrderRequest req, Authentication auth) {
        check(tenant, auth);
        return orders.checkout(tenant, req);
    }

    @GetMapping("/settings")
    public TenantSettings settings(@PathVariable long tenant, Authentication auth) {
        check(tenant, auth);
        return repo.settings(tenant);
    }

    @PutMapping("/settings")
    public TenantSettings updateSettings(@PathVariable long tenant,
            @RequestBody TenantSettingsUpdate request, Authentication auth) {
        access.requireAdmin(tenant, auth);
        String name = request.name();
        if (name == null || name.isBlank() || name.length() > 120) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "Pavadinimas privalomas (iki 120 simbolių)");
        }
        if (request.freeShippingThreshold() == null || request.freeShippingThreshold().signum() < 0
                || request.freeShippingThreshold().compareTo(new java.math.BigDecimal("10000.00")) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "Nemokamo pristatymo riba turi būti nuo 0 iki 10000 €");
        }
        return repo.updateSettings(tenant, name.trim(), request.freeShippingThreshold().setScale(2, java.math.RoundingMode.HALF_UP));
    }
}
