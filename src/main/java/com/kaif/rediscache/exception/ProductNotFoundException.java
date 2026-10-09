package com.kaif.rediscache.exception;

public class ProductNotFoundException extends ResourceNotFoundException {

    public ProductNotFoundException(Long id) {
        super("Product with id " + id + " not found");
    }
}
