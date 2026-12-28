package com.example.pizzadelivery.events.config;

import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.kafka.support.converter.StringJacksonJsonMessageConverter;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.FixedBackOff;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
public class EventListenerConfiguration {

    private static final int ANY_PARTITION = -1;

    @Bean
    StringJacksonJsonMessageConverter eventMessageConverter(JsonMapper jsonMapper) {
        return new StringJacksonJsonMessageConverter(jsonMapper);
    }

    @Bean
    DefaultErrorHandler eventErrorHandler(
            KafkaTemplate<String, String> kafkaTemplate, EventSupportProperties eventSupportProperties) {
        var deadLetterPartition = new TopicPartition(eventSupportProperties.deadLetterTopic(), ANY_PARTITION);
        var recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate, (record, exception) -> deadLetterPartition);
        var retry = eventSupportProperties.retry();
        var errorHandler = new DefaultErrorHandler(recoverer, buildLimitedBackOff(retry));
        var unlimitedBackOff = new FixedBackOff(
                retry.databaseUnavailableInterval().toMillis(), FixedBackOff.UNLIMITED_ATTEMPTS);
        errorHandler.setBackOffFunction(
                (record, exception) -> isDatabaseUnavailable(exception) ? unlimitedBackOff : null);
        return errorHandler;
    }

    private BackOff buildLimitedBackOff(EventSupportProperties.Retry retry) {
        var backOff = new ExponentialBackOffWithMaxRetries(retry.maxRetries());
        backOff.setInitialInterval(retry.initialInterval().toMillis());
        backOff.setMultiplier(retry.multiplier());
        return backOff;
    }

    private boolean isDatabaseUnavailable(Throwable exception) {
        for (var cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof CannotCreateTransactionException
                    || cause instanceof DataAccessResourceFailureException) {
                return true;
            }
        }
        return false;
    }
}
