package lt.gameshelf.service;
import java.math.*;
import java.util.*;
import lt.gameshelf.domain.Models.*;
import org.springframework.stereotype.Component;
@Component
public class BundleDiscount implements DiscountRule {
 public String name(){return "KOMPLEKTAS10";}
 public BigDecimal calculate(List<OrderLine> lines,List<Game> games,String code){
  Map<String,Set<Long>> platformGames=new HashMap<>();
  for(Game g:games)platformGames.computeIfAbsent(g.platform(),k->new HashSet<>()).add(g.id());
  boolean eligible=platformGames.values().stream().anyMatch(s->s.size()>=3);
  if(!eligible)return new BigDecimal("0.00");
  return lines.stream().map(OrderLine::lineTotal).reduce(BigDecimal.ZERO,BigDecimal::add).multiply(new BigDecimal("0.10")).setScale(2,RoundingMode.HALF_UP);
 }
}
