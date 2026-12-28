package com.example.pizzadelivery.order.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class ApiDocsCorsConfiguration implements WebMvcConfigurer {

    private final OrderProperties orderProperties;

    ApiDocsCorsConfiguration(OrderProperties orderProperties) {
        this.orderProperties = orderProperties;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins(orderProperties.apiDocsOrigin())
                .allowedMethods("GET", "POST");
    }
}
