package lt.gameshelf.service;
import java.math.*;
import java.util.*;
import lt.gameshelf.domain.Models.*;
import org.springframework.stereotype.Component;
@Component
public class NewGamesDiscount implements DiscountRule {
 public String name(){return "ZAIDIMAI15";}
 public BigDecimal calculate(List<OrderLine> lines,List<Game> games,String code){
  if(!"ZAIDIMAI15".equals(code))return new BigDecimal("0.00");
  BigDecimal newTotal=BigDecimal.ZERO;
  for(int i=0;i<games.size();i++)if("NEW".equals(games.get(i).condition()))newTotal=newTotal.add(lines.get(i).lineTotal());
  return newTotal.multiply(new BigDecimal("0.15")).setScale(2,RoundingMode.HALF_UP);
 }
}
