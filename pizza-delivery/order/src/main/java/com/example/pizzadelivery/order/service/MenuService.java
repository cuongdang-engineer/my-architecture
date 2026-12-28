package com.example.pizzadelivery.order.service;

import com.example.pizzadelivery.order.config.OrderProperties;
import com.example.pizzadelivery.order.dto.PlaceOrderRequest;
import com.example.pizzadelivery.order.repository.OrderItem;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class MenuService {

    private final Map<String, OrderProperties.MenuItem> menuItemsByCode;

    MenuService(OrderProperties orderProperties) {
        this.menuItemsByCode = orderProperties.menu().stream()
                .collect(Collectors.toUnmodifiableMap(OrderProperties.MenuItem::code, Function.identity()));
    }

    public List<OrderItem> priceItems(List<PlaceOrderRequest.Item> requestedItems) {
        return requestedItems.stream().map(this::priceItem).toList();
    }

    private OrderItem priceItem(PlaceOrderRequest.Item requestedItem) {
        var menuItem = menuItemsByCode.get(requestedItem.productCode());
        if (menuItem == null) {
            throw new OrderException(OrderErrorCode.UNKNOWN_PRODUCT);
        }
        return new OrderItem(menuItem.code(), menuItem.name(), requestedItem.quantity(), menuItem.priceCents());
    }
}
