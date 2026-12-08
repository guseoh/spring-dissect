package dev.guseoh.shop.product;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    private long price;

    private int stock;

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
}
