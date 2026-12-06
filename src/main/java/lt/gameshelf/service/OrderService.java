package lt.gameshelf.service;
import java.math.*;
import java.time.*;
import java.util.*;
import lt.gameshelf.domain.Models.*;
import lt.gameshelf.api.ApiException;
import lt.gameshelf.storage.GameRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class OrderService {
 private final GameRepository repo; private final PricingService pricing;
 public OrderService(GameRepository repo,PricingService pricing){this.repo=repo;this.pricing=pricing;}
 @Transactional
 public OrderResult checkout(long tenant,OrderRequest req){
  if(!repo.tenantExists(tenant))throw new ApiException(HttpStatus.NOT_FOUND,"TENANT_NOT_FOUND","Parduotuvė nerasta");
  if(req==null||req.items()==null||req.items().isEmpty())throw new ApiException(HttpStatus.BAD_REQUEST,"EMPTY_CART","Krepšelis tuščias");
  Buyer buyer=repo.buyer(tenant,req.buyerId());
  Map<String,Integer> consolidated=new LinkedHashMap<>();
  for(CartItem item:req.items()){
   if(item.quantity()<=0||item.quantity()>1000||item.condition()==null)throw new ApiException(HttpStatus.BAD_REQUEST,"INVALID_QUANTITY","Kiekis turi būti tarp 1 ir 1000, būklė būtina");
   String key=item.gameId()+"/"+item.condition();
   consolidated.merge(key,item.quantity(),Integer::sum);
  }
  List<Game> games=new ArrayList<>();List<OrderLine> lines=new ArrayList<>();
  int age=Period.between(buyer.birthDate(),LocalDate.now()).getYears();
  for(var entry:consolidated.entrySet()){
   String[] parts=entry.getKey().split("/",2);
   Game game=repo.game(tenant,Long.parseLong(parts[0]),parts[1]);int qty=entry.getValue();
   if(age<18&&game.pegi()>=18)throw new ApiException(HttpStatus.BAD_REQUEST,"AGE_RESTRICTED","Per jaunas pirkėjas: PEGI 18 – "+game.title());
   if(game.stock()<qty)throw new ApiException(HttpStatus.CONFLICT,"INSUFFICIENT_STOCK","Nepakankamas likutis: "+game.title()+", turima "+game.stock()+", prašoma "+qty);
   games.add(game);lines.add(new OrderLine(game.id(),game.title(),qty,game.price(),game.price().multiply(BigDecimal.valueOf(qty)).setScale(2,RoundingMode.HALF_UP)));
  }
  boolean hasVoucher=req.voucherCode()!=null&&!req.voucherCode().isBlank();
  BigDecimal voucher=hasVoucher?repo.voucher(tenant,req.voucherCode()):BigDecimal.ZERO;
  PriceResult p=pricing.calculate(lines,games,req.discountCode(),voucher,req.deliveryMethod(),repo.freeShippingThreshold(tenant));
  // Atnaujinimas su WHERE stock >= ? yra atominis; nesėkmė grąžina visą transakciją.
  for(int i=0;i<games.size();i++)repo.takeStock(tenant,games.get(i),lines.get(i).quantity());
  if(hasVoucher)repo.redeemVoucher(tenant,req.voucherCode());
  long id=repo.createOrder(tenant,buyer.id(),p);
  for(OrderLine line:lines)repo.addOrderLine(id,tenant,line);
  return new OrderResult(id,tenant,p.subtotal(),p.discountName(),p.discount(),p.voucherDiscount(),p.shipping(),p.total(),lines);
 }
}
