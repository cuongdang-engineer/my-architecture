package com.example.pizzadelivery.payment.service;

import com.example.pizzadelivery.events.dto.EventEnvelope;
import com.example.pizzadelivery.events.repository.ProcessedEventRepository;
import com.example.pizzadelivery.events.service.OutboxService;
import com.example.pizzadelivery.payment.dto.OrderReceivedData;
import com.example.pizzadelivery.payment.dto.PaymentAmountData;
import com.example.pizzadelivery.payment.dto.PaymentFailedData;
import com.example.pizzadelivery.payment.dto.PaymentResponse;
import com.example.pizzadelivery.payment.dto.SimulatedFailure;
import com.example.pizzadelivery.payment.repository.PaymentRepository;
import com.example.pizzadelivery.payment.repository.PaymentStatus;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class PaymentService {

    private static final String CARD_DECLINED_REASON = "The card was declined";

    private final PaymentRepository paymentRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final OutboxService outboxService;
    private final JsonMapper jsonMapper;

    PaymentService(
            PaymentRepository paymentRepository,
            ProcessedEventRepository processedEventRepository,
            OutboxService outboxService,
            JsonMapper jsonMapper) {
        this.paymentRepository = paymentRepository;
        this.processedEventRepository = processedEventRepository;
        this.outboxService = outboxService;
        this.jsonMapper = jsonMapper;
    }

    public PaymentResponse getPayment(UUID orderId) {
        var payment = paymentRepository.findPayment(orderId)
                .orElseThrow(() -> new PaymentException(PaymentErrorCode.PAYMENT_NOT_FOUND));
        return new PaymentResponse(
                payment.orderId(), payment.status(), payment.amountCents(), payment.updatedAt());
    }

    @Transactional
    public void handleEvent(EventEnvelope event) {
        if (!processedEventRepository.saveIfAbsent(event.eventId())) {
            return;
        }
        var orderId = event.orderId();
        switch (event.type()) {
            case PaymentEventTypes.ORDER_RECEIVED ->
                    takePayment(orderId, jsonMapper.treeToValue(event.data(), OrderReceivedData.class));
            case PaymentEventTypes.KITCHEN_REJECTED, PaymentEventTypes.DELIVERY_FAILED -> refundPayment(orderId);
            default -> { }
        }
    }

    private void takePayment(UUID orderId, OrderReceivedData order) {
        int amountCents = order.totalCents();
        if (order.simulateFailure() == SimulatedFailure.PAYMENT) {
            if (paymentRepository.savePaymentIfAbsent(orderId, PaymentStatus.FAILED, amountCents)) {
                outboxService.saveEvent(
                        PaymentEventTypes.PAYMENT_FAILED, orderId, new PaymentFailedData(CARD_DECLINED_REASON));
            }
            return;
        }
        if (paymentRepository.savePaymentIfAbsent(orderId, PaymentStatus.AUTHORIZED, amountCents)) {
            outboxService.saveEvent(
                    PaymentEventTypes.PAYMENT_AUTHORIZED, orderId, new PaymentAmountData(amountCents));
        }
    }

    private void refundPayment(UUID orderId) {
        paymentRepository.updateStatus(orderId, PaymentStatus.AUTHORIZED, PaymentStatus.REFUNDED)
                .ifPresent(payment -> outboxService.saveEvent(
                        PaymentEventTypes.PAYMENT_REFUNDED, orderId, new PaymentAmountData(payment.amountCents())));
    }
}
