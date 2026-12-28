package com.example.pizzadelivery.events.config;

import com.example.pizzadelivery.events.repository.OrderEventRepository;
import com.example.pizzadelivery.events.repository.OutboxRepository;
import com.example.pizzadelivery.events.repository.ProcessedEventRepository;
import com.example.pizzadelivery.events.scheduler.OutboxRelayScheduler;
import com.example.pizzadelivery.events.service.OutboxRelayService;
import com.example.pizzadelivery.events.service.OutboxService;
import java.time.Clock;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.scheduling.annotation.EnableScheduling;

@AutoConfiguration
@EnableScheduling
@EnableConfigurationProperties(EventSupportProperties.class)
@Import({
    EventListenerConfiguration.class,
    OrderEventRepository.class,
    OutboxRepository.class,
    ProcessedEventRepository.class,
    OutboxService.class,
    OutboxRelayService.class,
    OutboxRelayScheduler.class
})
public class EventSupportAutoConfiguration {

    private static final int EVENT_PARTITIONS = 3;

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    NewTopic orderEventsTopic(EventSupportProperties eventSupportProperties) {
        return TopicBuilder.name(eventSupportProperties.topic()).partitions(EVENT_PARTITIONS).replicas(1).build();
    }

    @Bean
    NewTopic deadLetterTopic(EventSupportProperties eventSupportProperties) {
        return TopicBuilder.name(eventSupportProperties.deadLetterTopic()).partitions(1).replicas(1).build();
    }
}
