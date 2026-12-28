package com.example.lab.inventory.controller;

import com.example.lab.inventory.dto.StockResponse;
import com.example.lab.inventory.service.InventoryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StockController {

    private final InventoryService inventoryService;

    StockController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping("/stock/{productId}")
    StockResponse findStock(@PathVariable String productId) {
        return inventoryService.findStock(productId);
    }
}
