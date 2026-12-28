package com.example.lab.order.repository;

import com.example.lab.order.dto.StockResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;

public interface StockRepository {

    @GetExchange("/stock/{productId}")
    StockResponse findStock(@PathVariable String productId);
}
