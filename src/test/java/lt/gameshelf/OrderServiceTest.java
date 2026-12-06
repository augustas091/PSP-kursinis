package lt.gameshelf;
import java.math.BigDecimal;
import java.util.List;
import lt.gameshelf.domain.Models.*;
import lt.gameshelf.service.OrderService;
import lt.gameshelf.storage.GameRepository;
import lt.gameshelf.api.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
@Transactional
@TestPropertySource(properties={"spring.datasource.url=jdbc:h2:mem:gameshelf-tests;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"})
class OrderServiceTest {
 @Autowired OrderService service; @Autowired GameRepository repo;
 private static OrderRequest request(long buyer,List<CartItem> items,String discount,String voucher,String shipping){return new OrderRequest(buyer,items,discount,voucher,shipping);}
 private static List<CartItem> ps5(){return List.of(new CartItem(1,"NEW",1),new CartItem(2,"NEW",1),new CartItem(3,"NEW",1));}
 private static void amount(String expected,BigDecimal actual){assertEquals(0,new BigDecimal(expected).compareTo(actual));}
 @Test void iprastasKomplektoUzsakymas(){OrderResult r=service.checkout(1,request(101,ps5(),null,null,"COURIER"));amount("120.00",r.subtotal());amount("12.00",r.discount());amount("0.00",r.shipping());amount("108.00",r.total());assertEquals("KOMPLEKTAS10",r.discountName());assertEquals(4,repo.game(1,1,"NEW").stock());}
 @Test void nuolaiduKonfliktasParenkaDidesne(){OrderResult r=service.checkout(1,request(101,ps5(),"ZAIDIMAI15",null,"COURIER"));amount("18.00",r.discount());amount("102.00",r.total());assertEquals("ZAIDIMAI15",r.discountName());}
 @Test void pristatymoRiba(){OrderResult at50=service.checkout(1,request(101,List.of(new CartItem(5,"NEW",1)),null,null,"COURIER"));amount("50.00",at50.total());amount("0.00",at50.shipping());OrderResult below=service.checkout(1,request(101,List.of(new CartItem(6,"NEW",1)),null,null,"COURIER"));amount("53.98",below.total());amount("3.99",below.shipping());}
 @Test void nemokamoPristatymoRibaKeiciaTikPasirinktoKlientoUzsakymoElgesi(){
  repo.updateSettings(1,"GameShelf Vilnius",new BigDecimal("20.00"));
  OrderResult vilnius=service.checkout(1,request(101,List.of(new CartItem(4,"USED",1)),null,null,"COURIER"));
  OrderResult kaunas=service.checkout(2,request(201,List.of(new CartItem(22,"USED",1)),null,null,"COURIER"));
  amount("0.00",vilnius.shipping());amount("3.99",kaunas.shipping());
  assertEquals(0,new BigDecimal("20.00").compareTo(repo.settings(1).freeShippingThreshold()));
  assertEquals(0,new BigDecimal("50.00").compareTo(repo.settings(2).freeShippingThreshold()));
 }
 @Test void klaidaNepakankamasLikutisNiekoNenuraso(){ApiException e=assertThrows(ApiException.class,()->service.checkout(1,request(101,List.of(new CartItem(4,"USED",2)),null,null,"COURIER")));assertEquals("INSUFFICIENT_STOCK",e.code());assertEquals(1,repo.game(1,4,"USED").stock());assertEquals(0,repo.orders(1).size());}
 @Test void amziausRibojimas(){ApiException e=assertThrows(ApiException.class,()->service.checkout(1,request(102,List.of(new CartItem(4,"USED",1)),null,null,"PICKUP")));assertEquals("AGE_RESTRICTED",e.code());assertEquals(1,repo.game(1,4,"USED").stock());}
 @Test void dovanuCekioEiliskumas(){OrderResult r=service.checkout(1,request(101,ps5(),"ZAIDIMAI15","DOVANA30","COURIER"));amount("18.00",r.discount());amount("30.00",r.voucherDiscount());amount("72.00",r.total());}
 @Test void dovanuCekisNegaliPadarytiNeigiamosSumos(){OrderResult r=service.checkout(1,request(101,List.of(new CartItem(3,"NEW",1)),null,"DOVANA150","COURIER"));amount("20.00",r.voucherDiscount());amount("3.99",r.total());}
 @Test void klientuIzoliacijaNegalimaSkaitytiArKeistiSvetimuDuomenu(){
  assertTrue(repo.games(2).stream().noneMatch(g->g.id()==1));
  ApiException game=assertThrows(ApiException.class,()->repo.game(2,1,"NEW"));assertEquals("GAME_NOT_FOUND",game.code());
  ApiException buyer=assertThrows(ApiException.class,()->service.checkout(2,request(101,List.of(new CartItem(21,"NEW",1)),null,null,"PICKUP")));assertEquals("BUYER_NOT_FOUND",buyer.code());
  ApiException foreignGame=assertThrows(ApiException.class,()->service.checkout(2,request(201,List.of(new CartItem(1,"NEW",1)),null,null,"PICKUP")));assertEquals("GAME_NOT_FOUND",foreignGame.code());
  assertEquals(5,repo.game(1,1,"NEW").stock());assertEquals(4,repo.game(2,21,"NEW").stock());
  OrderResult own=service.checkout(1,request(101,List.of(new CartItem(1,"NEW",1)),null,null,"PICKUP"));
  ApiException order=assertThrows(ApiException.class,()->repo.order(2,own.orderId()));assertEquals("ORDER_NOT_FOUND",order.code());
 }
 @Test void duKartusTasPatsZaidimasKrepselyjeNeapeinaLikuciu(){ApiException e=assertThrows(ApiException.class,()->service.checkout(1,request(101,List.of(new CartItem(4,"USED",1),new CartItem(4,"USED",1)),null,null,"PICKUP")));assertEquals("INSUFFICIENT_STOCK",e.code());}
}
