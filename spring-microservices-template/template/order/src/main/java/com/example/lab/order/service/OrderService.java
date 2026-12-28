package com.example.lab.order.service;

import com.example.lab.order.dto.OrderPlacedEvent;
import com.example.lab.order.dto.OrderResponse;
import com.example.lab.order.dto.PlaceOrderRequest;
import com.example.lab.order.repository.OrderEventRepository;
import com.example.lab.order.repository.OrderRepository;
import com.example.lab.order.repository.StockRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class OrderService {

    private final StockRepository stockRepository;
    private final OrderRepository orderRepository;
    private final OrderEventRepository orderEventRepository;

    OrderService(
            StockRepository stockRepository,
            OrderRepository orderRepository,
            OrderEventRepository orderEventRepository) {
        this.stockRepository = stockRepository;
        this.orderRepository = orderRepository;
        this.orderEventRepository = orderEventRepository;
    }

    public OrderResponse placeOrder(PlaceOrderRequest request) {
        var stock = stockRepository.findStock(request.productId());
        if (stock.available() < request.quantity()) {
            throw new OutOfStockException(request.productId());
        }
        var orderId = UUID.randomUUID();
        orderRepository.saveOrder(orderId, request.productId(), request.quantity());
        orderEventRepository.publishOrderPlaced(
                new OrderPlacedEvent(orderId, request.productId(), request.quantity()));
        return new OrderResponse(orderId);
    }
}
