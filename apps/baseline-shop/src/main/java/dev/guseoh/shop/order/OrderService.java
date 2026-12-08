package dev.guseoh.shop.order;

import java.time.Clock;
import java.time.temporal.ChronoUnit;

import dev.guseoh.shop.common.NotFoundException;
import dev.guseoh.shop.common.PageResponse;
import dev.guseoh.shop.customer.Customer;
import dev.guseoh.shop.customer.CustomerRepository;
import dev.guseoh.shop.product.Product;
import dev.guseoh.shop.product.ProductRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class OrderService {

    private final OrderRepository orders;
    private final CustomerRepository customers;
    private final ProductRepository products;
    private final Clock clock;

    OrderService(OrderRepository orders, CustomerRepository customers, ProductRepository products, Clock clock) {
        this.orders = orders;
        this.customers = customers;
        this.products = products;
        this.clock = clock;
    }

    /** 지연 로딩을 그대로 두었다. 주문 수에 비례해 SQL이 늘어나는 N+1이 기준선 동작이다. */
    @Transactional
    PageResponse<OrderResponse> list(int page, int size) {
        return PageResponse.of(orders.findAll(PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"))),
                OrderResponse::from);
    }

    @Transactional
    OrderResponse get(long id) {
        return orders.findById(id).map(OrderResponse::from)
                .orElseThrow(() -> new NotFoundException("order", id));
    }

    @Transactional
    OrderResponse place(CreateOrderRequest request) {
        Customer customer = customers.findById(request.customerId())
                .orElseThrow(() -> new NotFoundException("customer", request.customerId()));
        Order order = new Order(customer, clock.instant().truncatedTo(ChronoUnit.MICROS));
        for (CreateOrderRequest.Line line : request.items()) {
            Product product = products.findById(line.productId())
                    .orElseThrow(() -> new NotFoundException("product", line.productId()));
            product.decreaseStock(line.quantity());
            order.addItem(product, line.quantity());
        }
        return OrderResponse.from(orders.save(order));
    }
}
