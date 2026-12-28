package com.example.pizzadelivery.kitchen.scheduler;

import com.example.pizzadelivery.kitchen.service.TicketStepService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TicketStepScheduler {

    private final TicketStepService ticketStepService;

    TicketStepScheduler(TicketStepService ticketStepService) {
        this.ticketStepService = ticketStepService;
    }

    @Scheduled(fixedDelayString = "${kitchen.step-poll-interval}")
    void completeDueSteps() {
        ticketStepService.completeDueSteps();
    }
}
