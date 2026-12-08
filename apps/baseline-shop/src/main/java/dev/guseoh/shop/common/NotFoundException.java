package dev.guseoh.shop.common;

public class NotFoundException extends RuntimeException {

    public NotFoundException(String resource, long id) {
        super(resource + " " + id + " not found");
    }
}
