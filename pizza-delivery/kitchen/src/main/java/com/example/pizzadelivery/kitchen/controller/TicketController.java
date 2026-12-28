package com.example.pizzadelivery.kitchen.controller;

import com.example.pizzadelivery.kitchen.dto.TicketResponse;
import com.example.pizzadelivery.kitchen.service.TicketService;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TicketController {

    private final TicketService ticketService;

    TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @GetMapping("/tickets/{orderId}")
    TicketResponse getTicket(@PathVariable UUID orderId) {
        return ticketService.getTicket(orderId);
    }
}
