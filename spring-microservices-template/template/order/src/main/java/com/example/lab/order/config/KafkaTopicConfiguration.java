package com.example.lab.order.config;

import com.example.lab.order.repository.OrderEventRepository;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration(proxyBeanMethods = false)
public class KafkaTopicConfiguration {

    @Bean
    NewTopic orderPlacedTopic() {
        return TopicBuilder.name(OrderEventRepository.ORDER_PLACED_TOPIC).partitions(3).replicas(1).build();
    }
}
