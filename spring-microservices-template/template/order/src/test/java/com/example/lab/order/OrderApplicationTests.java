package com.example.lab.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab.order.dto.StockResponse;
import com.example.lab.order.repository.OrderEventRepository;
import com.example.lab.order.repository.StockRepository;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OrderApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ConsumerFactory<Object, Object> consumerFactory;

    @Autowired
    private JdbcClient jdbcClient;

    @MockitoBean
    private StockRepository stockRepository;

    @Test
    void publishesOrderPlaced() throws Exception {
        when(stockRepository.findStock("book")).thenReturn(new StockResponse("book", 5));

        placeOrder(2).andExpect(status().isCreated());
        assertThat(jdbcClient.sql("SELECT count(*) FROM orders").query(Integer.class).single()).isEqualTo(1);

        var properties = new Properties();
        properties.setProperty("auto.offset.reset", "earliest");
        try (var consumer = consumerFactory.createConsumer("order-test", "", "", properties)) {
            consumer.subscribe(List.of(OrderEventRepository.ORDER_PLACED_TOPIC));
            var record = KafkaTestUtils.getSingleRecord(consumer, OrderEventRepository.ORDER_PLACED_TOPIC);
            assertThat(record.value().toString()).contains("\"productId\":\"book\"");
        }
    }

    @Test
    void rejectsOrderWhenStockIsTooLow() throws Exception {
        when(stockRepository.findStock("book")).thenReturn(new StockResponse("book", 1));

        placeOrder(2).andExpect(status().isConflict());
    }

    private ResultActions placeOrder(int quantity) throws Exception {
        return mockMvc.perform(post("/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":\"book\",\"quantity\":" + quantity + "}"));
    }
}
