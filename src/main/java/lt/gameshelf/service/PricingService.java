package lt.gameshelf.service;
import java.math.*;
import java.util.*;
import lt.gameshelf.domain.Models.*;
import lt.gameshelf.api.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
@Service
public class PricingService {
 private final List<DiscountRule> rules;
 public PricingService(List<DiscountRule> rules){this.rules=rules;}
 public PriceResult calculate(List<OrderLine> lines,List<Game> games,String discountCode,BigDecimal voucher,String delivery,BigDecimal freeShippingThreshold){
  if(discountCode!=null&&!discountCode.isBlank()&&!"ZAIDIMAI15".equals(discountCode))throw new ApiException(HttpStatus.BAD_REQUEST,"INVALID_DISCOUNT","Nežinomas nuolaidos kodas");
  if(!"COURIER".equals(delivery)&&!"PICKUP".equals(delivery))throw new ApiException(HttpStatus.BAD_REQUEST,"INVALID_DELIVERY","Pristatymas turi būti COURIER arba PICKUP");
  BigDecimal subtotal=lines.stream().map(OrderLine::lineTotal).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2,RoundingMode.HALF_UP);
  String chosen="NĖRA";BigDecimal best=new BigDecimal("0.00");
  for(DiscountRule rule:rules){BigDecimal calculated=rule.calculate(lines,games,discountCode);if(calculated.compareTo(best)>0){best=calculated;chosen=rule.name();}}
  BigDecimal afterPercent=subtotal.subtract(best).setScale(2,RoundingMode.HALF_UP);
  BigDecimal voucherUsed=afterPercent.min(voucher).setScale(2,RoundingMode.HALF_UP);
  BigDecimal afterVoucher=afterPercent.subtract(voucherUsed).setScale(2,RoundingMode.HALF_UP);
  BigDecimal shipping="COURIER".equals(delivery)&&afterVoucher.compareTo(freeShippingThreshold)<0?new BigDecimal("3.99"):new BigDecimal("0.00");
  return new PriceResult(subtotal,chosen,best,voucherUsed,shipping,afterVoucher.add(shipping).setScale(2,RoundingMode.HALF_UP));
 }
}
