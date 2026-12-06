package lt.gameshelf.domain;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
public final class Models {
 private Models() {}
 public record Game(long id,long tenantId,String title,String platform,String condition,int pegi,BigDecimal price,int stock) {}
 public record Buyer(long id,long tenantId,String name,LocalDate birthDate) {}
 public record CartItem(long gameId,String condition,int quantity) {}
 public record OrderRequest(long buyerId,List<CartItem> items,String discountCode,String voucherCode,String deliveryMethod) {}
 public record OrderLine(long gameId,String title,int quantity,BigDecimal unitPrice,BigDecimal lineTotal) {}
 public record OrderResult(long orderId,long tenantId,BigDecimal subtotal,String discountName,BigDecimal discount,BigDecimal voucherDiscount,BigDecimal shipping,BigDecimal total,List<OrderLine> items) {}
 public record PriceResult(BigDecimal subtotal,String discountName,BigDecimal discount,BigDecimal voucherDiscount,BigDecimal shipping,BigDecimal total) {}
 public record TenantSettings(long id,String name,BigDecimal freeShippingThreshold) {}
 public record TenantSettingsUpdate(String name,BigDecimal freeShippingThreshold) {}
}
