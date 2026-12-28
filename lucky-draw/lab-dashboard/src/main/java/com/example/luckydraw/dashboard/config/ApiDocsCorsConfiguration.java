package com.example.luckydraw.dashboard.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class ApiDocsCorsConfiguration implements WebMvcConfigurer {

    private final LabProperties labProperties;

    ApiDocsCorsConfiguration(LabProperties labProperties) {
        this.labProperties = labProperties;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/lab/**")
                .allowedOrigins(labProperties.apiDocsOrigin())
                .allowedMethods("GET", "POST");
    }
}
