package lt.gameshelf.service;
import java.math.BigDecimal;
import java.util.List;
import lt.gameshelf.domain.Models.*;
public interface DiscountRule {
 String name();
 BigDecimal calculate(List<OrderLine> lines,List<Game> games,String code);
}
