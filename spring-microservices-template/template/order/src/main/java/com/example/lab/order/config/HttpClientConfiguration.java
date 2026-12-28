package com.example.lab.order.config;

import com.example.lab.order.repository.StockRepository;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.service.registry.ImportHttpServices;

@Configuration(proxyBeanMethods = false)
@ImportHttpServices(group = "inventory", types = StockRepository.class)
public class HttpClientConfiguration {
}
