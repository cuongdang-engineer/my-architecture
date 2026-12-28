package com.example.pizzadelivery.order.service;

import org.springframework.http.HttpStatus;

public enum OrderErrorCode {
    ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, "The order does not exist"),
    UNKNOWN_PRODUCT(HttpStatus.BAD_REQUEST, "The product is not on the menu");

    private final HttpStatus status;
    private final String message;

    OrderErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String message() {
        return message;
    }
}
