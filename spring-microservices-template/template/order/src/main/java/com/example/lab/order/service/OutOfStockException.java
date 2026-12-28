package com.example.lab.order.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class OutOfStockException extends RuntimeException {

    OutOfStockException(String productId) {
        super("Not enough stock for " + productId);
    }
}
