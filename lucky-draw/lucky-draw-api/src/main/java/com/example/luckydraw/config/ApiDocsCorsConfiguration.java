package com.example.luckydraw.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class ApiDocsCorsConfiguration implements WebMvcConfigurer {

    private final LuckyDrawProperties luckyDrawProperties;

    ApiDocsCorsConfiguration(LuckyDrawProperties luckyDrawProperties) {
        this.luckyDrawProperties = luckyDrawProperties;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins(luckyDrawProperties.apiDocsOrigin())
                .allowedMethods("GET", "POST");
    }
}
