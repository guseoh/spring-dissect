package dev.guseoh.shop.product;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    private long price;

    private int stock;

    protected Product() {
    }

    /**
     * 읽은 값에서 빼고 dirty checking으로 저장한다. 잠금이 없어 동시 주문에서 갱신이 유실될 수
     * 있다. 기준선이 의도적으로 가진 결함이며 동시성 실험의 대상이다.
     */
    public void decreaseStock(int quantity) {
        if (stock < quantity) {
            throw new OutOfStockException(id);
        }
        stock -= quantity;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public long getPrice() {
        return price;
    }

    public int getStock() {
        return stock;
    }
}
