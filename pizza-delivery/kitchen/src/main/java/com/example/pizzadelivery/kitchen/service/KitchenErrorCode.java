package com.example.pizzadelivery.kitchen.service;

import org.springframework.http.HttpStatus;

public enum KitchenErrorCode {
    TICKET_NOT_FOUND(HttpStatus.NOT_FOUND, "The ticket does not exist");

    private final HttpStatus status;
    private final String message;

    KitchenErrorCode(HttpStatus status, String message) {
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
