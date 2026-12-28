package com.example.pizzadelivery.payment.controller;

import com.example.pizzadelivery.payment.dto.PaymentResponse;
import com.example.pizzadelivery.payment.service.PaymentService;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PaymentController {

    private final PaymentService paymentService;

    PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/payments/{orderId}")
    PaymentResponse getPayment(@PathVariable UUID orderId) {
        return paymentService.getPayment(orderId);
    }
}
