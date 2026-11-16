package lt.gameshelf.api;
import java.util.*;
import lt.gameshelf.domain.Models.*;
import lt.gameshelf.service.OrderService;
import lt.gameshelf.storage.GameRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/tenants/{tenant}")
public class GameController {
 private final GameRepository repo;private final OrderService orders;
 public GameController(GameRepository repo,OrderService orders){this.repo=repo;this.orders=orders;}
 private void check(long tenant){if(!repo.tenantExists(tenant))throw new ApiException(HttpStatus.NOT_FOUND,"TENANT_NOT_FOUND","Parduotuvė nerasta");}
 @GetMapping("/games") public List<Game> games(@PathVariable long tenant){check(tenant);return repo.games(tenant);}
 @GetMapping("/buyers") public List<Buyer> buyers(@PathVariable long tenant){check(tenant);return repo.buyers(tenant);}
 @GetMapping("/orders") public List<Map<String,Object>> list(@PathVariable long tenant){check(tenant);return repo.orders(tenant);}
 @GetMapping("/orders/{id}") public Map<String,Object> details(@PathVariable long tenant,@PathVariable long id){check(tenant);Map<String,Object> result=new LinkedHashMap<>(repo.order(tenant,id));result.put("items",repo.orderLines(tenant,id));return result;}
 @PostMapping("/orders") public OrderResult checkout(@PathVariable long tenant,@RequestBody OrderRequest req){return orders.checkout(tenant,req);}
}
