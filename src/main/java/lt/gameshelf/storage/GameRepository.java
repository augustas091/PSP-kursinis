package lt.gameshelf.storage;
import java.sql.*;
import java.util.*;
import lt.gameshelf.domain.Models.*;
import lt.gameshelf.api.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
@Repository
public class GameRepository {
 private final JdbcTemplate db;
 public GameRepository(JdbcTemplate db){this.db=db;}
 private static final org.springframework.jdbc.core.RowMapper<Game> GAME=(r,n)->new Game(r.getLong("id"),r.getLong("tenant_id"),r.getString("title"),r.getString("platform"),r.getString("game_condition"),r.getInt("pegi"),r.getBigDecimal("price"),r.getInt("stock"));
 public List<Game> games(long tenant){return db.query("SELECT * FROM games WHERE tenant_id=? ORDER BY id",GAME,tenant);}
 public Game game(long tenant,long id,String condition){return db.query("SELECT * FROM games WHERE tenant_id=? AND id=? AND game_condition=?",GAME,tenant,id,condition).stream().findFirst().orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"GAME_NOT_FOUND","Žaidimas nerastas šiame kliente"));}
 public Buyer buyer(long tenant,long id){return db.query("SELECT * FROM buyers WHERE tenant_id=? AND id=?",(r,n)->new Buyer(r.getLong("id"),r.getLong("tenant_id"),r.getString("name"),r.getDate("birth_date").toLocalDate()),tenant,id).stream().findFirst().orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"BUYER_NOT_FOUND","Pirkėjas nerastas šiame kliente"));}
 public List<Buyer> buyers(long tenant){return db.query("SELECT * FROM buyers WHERE tenant_id=? ORDER BY id",(r,n)->new Buyer(r.getLong("id"),r.getLong("tenant_id"),r.getString("name"),r.getDate("birth_date").toLocalDate()),tenant);}
 public boolean tenantExists(long tenant){Integer count=db.queryForObject("SELECT COUNT(*) FROM tenants WHERE id=?",Integer.class,tenant);return count!=null&&count>0;}
 public boolean userBelongsToTenant(String username,long tenant){Integer count=db.queryForObject("SELECT COUNT(*) FROM store_users WHERE username=? AND tenant_id=?",Integer.class,username,tenant);return count!=null&&count>0;}
 public boolean isTenantAdmin(String username,long tenant){Integer count=db.queryForObject("SELECT COUNT(*) FROM store_users WHERE username=? AND tenant_id=? AND role='ADMIN'",Integer.class,username,tenant);return count!=null&&count>0;}
 public Map<String,Object> userDetails(String username){return db.queryForList("SELECT u.username,u.role,u.tenant_id,t.name AS tenant_name FROM store_users u JOIN tenants t ON t.id=u.tenant_id WHERE u.username=?",username).stream().findFirst().orElseThrow(()->new ApiException(HttpStatus.UNAUTHORIZED,"AUTH_REQUIRED","Prisijungimas būtinas"));}
 public TenantSettings settings(long tenant){return db.query("SELECT id,name,free_shipping_threshold FROM tenants WHERE id=?",(r,n)->new TenantSettings(r.getLong("id"),r.getString("name"),r.getBigDecimal("free_shipping_threshold")),tenant).stream().findFirst().orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"TENANT_NOT_FOUND","Parduotuvė nerasta"));}
 public TenantSettings updateSettings(long tenant,String name,BigDecimal threshold){int n=db.update("UPDATE tenants SET name=?,free_shipping_threshold=? WHERE id=?",name,threshold,tenant);if(n!=1)throw new ApiException(HttpStatus.NOT_FOUND,"TENANT_NOT_FOUND","Parduotuvė nerasta");return settings(tenant);}
 public BigDecimal freeShippingThreshold(long tenant){return db.queryForObject("SELECT free_shipping_threshold FROM tenants WHERE id=?",BigDecimal.class,tenant);}
 public BigDecimal voucher(long tenant,String code){return db.query("SELECT amount FROM vouchers WHERE tenant_id=? AND code=? AND redeemed=FALSE",(r,n)->r.getBigDecimal(1),tenant,code).stream().findFirst().orElseThrow(()->new ApiException(HttpStatus.BAD_REQUEST,"INVALID_VOUCHER","Čekis nerastas arba jau panaudotas"));}
 public void redeemVoucher(long tenant,String code){int count=db.update("UPDATE vouchers SET redeemed=TRUE WHERE tenant_id=? AND code=? AND redeemed=FALSE",tenant,code);if(count!=1)throw new ApiException(HttpStatus.CONFLICT,"VOUCHER_CONFLICT","Čekis jau panaudotas");}
 public void takeStock(long tenant,Game g,int qty){int updated=db.update("UPDATE games SET stock=stock-? WHERE tenant_id=? AND id=? AND game_condition=? AND stock>=?",qty,tenant,g.id(),g.condition(),qty);if(updated!=1)throw new ApiException(HttpStatus.CONFLICT,"INSUFFICIENT_STOCK","Nepakankamas likutis: "+g.title());}
 public long createOrder(long tenant,long buyer,PriceResult p){GeneratedKeyHolder keys=new GeneratedKeyHolder();
  db.update((PreparedStatementCreator)con->{PreparedStatement ps=con.prepareStatement("INSERT INTO orders(tenant_id,buyer_id,subtotal,discount_name,discount,voucher_discount,shipping,total) VALUES (?,?,?,?,?,?,?,?)",new String[]{"id"});ps.setLong(1,tenant);ps.setLong(2,buyer);ps.setBigDecimal(3,p.subtotal());ps.setString(4,p.discountName());ps.setBigDecimal(5,p.discount());ps.setBigDecimal(6,p.voucherDiscount());ps.setBigDecimal(7,p.shipping());ps.setBigDecimal(8,p.total());return ps;},keys);
  return Objects.requireNonNull(keys.getKey()).longValue();
 }
 public void addOrderLine(long id,long tenant,OrderLine line){db.update("INSERT INTO order_items(order_id,tenant_id,game_id,title,quantity,unit_price) VALUES (?,?,?,?,?,?)",id,tenant,line.gameId(),line.title(),line.quantity(),line.unitPrice());}
 public List<Map<String,Object>> orders(long tenant){return db.queryForList("SELECT id,tenant_id,buyer_id,subtotal,discount_name,discount,voucher_discount,shipping,total,created_at FROM orders WHERE tenant_id=? ORDER BY id DESC",tenant);}
 public Map<String,Object> order(long tenant,long id){return db.queryForList("SELECT id,tenant_id,buyer_id,subtotal,discount_name,discount,voucher_discount,shipping,total,created_at FROM orders WHERE tenant_id=? AND id=?",tenant,id).stream().findFirst().orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"ORDER_NOT_FOUND","Užsakymas nerastas šiame kliente"));}
 public List<Map<String,Object>> orderLines(long tenant,long orderId){order(tenant,orderId);return db.queryForList("SELECT game_id,title,quantity,unit_price FROM order_items WHERE tenant_id=? AND order_id=?",tenant,orderId);}
}
