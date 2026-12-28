package com.example.lab.inventory.service;

import com.example.lab.inventory.dto.OrderPlacedEvent;
import com.example.lab.inventory.dto.StockResponse;
import com.example.lab.inventory.repository.ReservationRepository;
import com.example.lab.inventory.repository.StockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private static final int INITIAL_STOCK = 100;

    private final StockRepository stockRepository;
    private final ReservationRepository reservationRepository;

    InventoryService(StockRepository stockRepository, ReservationRepository reservationRepository) {
        this.stockRepository = stockRepository;
        this.reservationRepository = reservationRepository;
    }

    public StockResponse findStock(String productId) {
        int available = stockRepository.findAvailable(productId).orElse(INITIAL_STOCK);
        return new StockResponse(productId, available);
    }

    @Transactional
    public void reserveStock(OrderPlacedEvent event) {
        if (reservationRepository.saveIfAbsent(event.orderId())) {
            stockRepository.decreaseAvailable(event.productId(), event.quantity(), INITIAL_STOCK);
        }
    }
}
