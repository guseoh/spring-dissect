package dev.guseoh.shop.product;

public record ProductResponse(long id, String name, long price, int stock) {

    static ProductResponse from(Product product) {
        return new ProductResponse(product.getId(), product.getName(), product.getPrice(), product.getStock());
    }
}
