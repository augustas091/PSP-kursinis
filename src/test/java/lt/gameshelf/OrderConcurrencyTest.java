package lt.gameshelf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import lt.gameshelf.api.ApiException;
import lt.gameshelf.domain.Models.CartItem;
import lt.gameshelf.domain.Models.OrderRequest;
import lt.gameshelf.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

/**
 * Repeats the I-stage 20-client race 50 times. Each race competes for five
 * copies of the same game; exactly five orders must succeed and stock must
 * never go below 0.
 */
@SpringBootTest
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:gameshelf-concurrency;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
class OrderConcurrencyTest {
    private static final int CLIENTS = 20;
    private static final int ROUNDS = 50;

    @Autowired OrderService service;
    @Autowired JdbcTemplate db;

    @Test
    void simultaneousCheckoutsNeverOversell() throws Exception {
        ExecutorService clients = Executors.newFixedThreadPool(CLIENTS);
        try {
            for (int round = 0; round < ROUNDS; round++) {
                resetStockAndOrders();
                CountDownLatch ready = new CountDownLatch(CLIENTS);
                CountDownLatch start = new CountDownLatch(1);
                AtomicInteger succeeded = new AtomicInteger();
                AtomicInteger rejectedForStock = new AtomicInteger();

                List<? extends Future<?>> attempts = java.util.stream.IntStream.range(0, CLIENTS)
                    .mapToObj(index -> clients.submit(() -> {
                        ready.countDown();
                        if (!start.await(10, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("Clients did not start together");
                        }
                        try {
                            service.checkout(1, new OrderRequest(101,
                                List.of(new CartItem(4, "USED", 1)), null, null, "PICKUP"));
                            succeeded.incrementAndGet();
                        } catch (ApiException ex) {
                            if ("INSUFFICIENT_STOCK".equals(ex.code())) {
                                rejectedForStock.incrementAndGet();
                            } else {
                                throw ex;
                            }
                        }
                        return null;
                    })).toList();

                assertTrue(ready.await(10, TimeUnit.SECONDS), "All clients should be ready");
                start.countDown();
                for (Future<?> attempt : attempts) attempt.get(20, TimeUnit.SECONDS);

                assertEquals(5, succeeded.get(), "Exactly five buyers can buy the five copies");
                assertEquals(CLIENTS - 5, rejectedForStock.get());
                assertEquals(0, db.queryForObject(
                    "SELECT stock FROM games WHERE tenant_id=1 AND id=4 AND game_condition='USED'", Integer.class));
                assertEquals(5, db.queryForObject(
                    "SELECT COUNT(*) FROM orders WHERE tenant_id=1", Integer.class));
                assertEquals(5, db.queryForObject(
                    "SELECT COALESCE(SUM(quantity), 0) FROM order_items", Integer.class));
            }
        } finally {
            clients.shutdownNow();
            assertTrue(clients.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    private void resetStockAndOrders() {
        db.update("DELETE FROM order_items");
        db.update("DELETE FROM orders");
        db.update("UPDATE games SET stock=5 WHERE tenant_id=1 AND id=4 AND game_condition='USED'");
    }
}
