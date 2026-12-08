package dev.guseoh.shop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** 고정 API 계약. 대안 구현은 같은 응답과 DB 상태를 내야 한다. */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@Testcontainers
class BaselineShopApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManagerFactory entityManagerFactory;

    @Test
    void seedIsFixed() {
        assertThat(count("customer")).isEqualTo(100);
        assertThat(count("product")).isEqualTo(1000);
        assertThat(count("orders")).isGreaterThanOrEqualTo(2000);
        assertThat(count("order_item")).isGreaterThanOrEqualTo(6000);
    }

    @Test
    void listsProductsInIdOrder() throws Exception {
        mvc.perform(get("/api/products?page=1&size=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(5))
                .andExpect(jsonPath("$.content[0].id").value(6))
                .andExpect(jsonPath("$.content[0].name").value("product-6"))
                .andExpect(jsonPath("$.content[0].price").value(1222))
                .andExpect(jsonPath("$.totalElements").value(1000));
    }

    @Test
    void getsSeededOrder() throws Exception {
        mvc.perform(get("/api/orders/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("customer-8"))
                .andExpect(jsonPath("$.createdAt").value("2026-01-01T00:01:00Z"))
                .andExpect(jsonPath("$.items.length()").value(3));
    }

    @Test
    void rejectsBadRequests() throws Exception {
        mvc.perform(get("/api/products/999999")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("product 999999 not found"));
        mvc.perform(get("/api/orders?size=101")).andExpect(status().isBadRequest());
        mvc.perform(order("{\"customerId\":1,\"items\":[]}")).andExpect(status().isBadRequest());
        mvc.perform(order("{\"customerId\":999999,\"items\":[{\"productId\":1,\"quantity\":1}]}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsFractionalNumbers() throws Exception {
        long orders = count("orders");

        mvc.perform(order("{\"customerId\":1,\"items\":[{\"productId\":30,\"quantity\":1.9}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(order("{\"customerId\":1,\"items\":[{\"productId\":30,\"quantity\":2.0}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(order("{\"customerId\":1.5,\"items\":[{\"productId\":30,\"quantity\":1}]}"))
                .andExpect(status().isBadRequest());

        assertThat(count("orders")).isEqualTo(orders);
    }

    @Test
    void acceptsNumericStringsUnknownFieldsAndRepeatedProducts() throws Exception {
        int before = stock(40);

        mvc.perform(order("""
                {"customerId":1,"coupon":"ignored",
                 "items":[{"productId":40,"quantity":"2"},{"productId":40,"quantity":1}]}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items.length()").value(2));

        assertThat(stock(40)).isEqualTo(before - 3);
    }

    @Test
    void returnsAnEmptyPageBeyondTheEnd() throws Exception {
        mvc.perform(get("/api/products?page=100000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(1000));
    }

    @Test
    void placingAnOrderDecreasesStock() throws Exception {
        int before = stock(10);

        mvc.perform(order("{\"customerId\":1,\"items\":[{\"productId\":10,\"quantity\":3}]}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.customerName").value("customer-1"))
                .andExpect(jsonPath("$.totalPrice").value(3 * 1370));

        assertThat(stock(10)).isEqualTo(before - 3);
    }

    @Test
    void outOfStockRollsBackTheWholeOrder() throws Exception {
        jdbc.update("update product set stock = 1 where id = 21");
        int before = stock(20);
        long orders = count("orders");

        mvc.perform(order("""
                {"customerId":1,"items":[{"productId":20,"quantity":1},{"productId":21,"quantity":2}]}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("product 21 is out of stock"));

        assertThat(stock(20)).isEqualTo(before);
        assertThat(count("orders")).isEqualTo(orders);
    }

    @Test
    void orderListHasNPlusOneQueries() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        mvc.perform(get("/api/orders?page=10&size=20")).andExpect(status().isOk());

        // 페이지 1 + count 1 + 주문마다 items 20 + 고객 · 상품 개별 조회
        assertThat(statistics.getPrepareStatementCount()).isGreaterThan(40);
    }

    private static org.springframework.test.web.servlet.RequestBuilder order(String json) {
        return post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(json);
    }

    private long count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Long.class);
    }

    private int stock(long productId) {
        return jdbc.queryForObject("select stock from product where id = ?", Integer.class, productId);
    }
}
