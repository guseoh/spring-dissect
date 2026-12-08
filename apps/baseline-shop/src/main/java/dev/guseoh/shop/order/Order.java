package dev.guseoh.shop.order;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import dev.guseoh.shop.customer.Customer;
import dev.guseoh.shop.product.Product;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Customer customer;

    private String status;

    private Instant createdAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("id")
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {
    }

    Order(Customer customer, Instant createdAt) {
        this.customer = customer;
        this.status = "PLACED";
        this.createdAt = createdAt;
    }

    void addItem(Product product, int quantity) {
        items.add(new OrderItem(this, product, quantity));
    }

    Long getId() {
        return id;
    }

    Customer getCustomer() {
        return customer;
    }

    String getStatus() {
        return status;
    }

    Instant getCreatedAt() {
        return createdAt;
    }

    List<OrderItem> getItems() {
        return items;
    }
}
