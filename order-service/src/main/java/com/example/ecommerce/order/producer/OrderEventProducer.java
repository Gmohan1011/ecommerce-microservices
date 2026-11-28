package com.example.ecommerce.order.producer;

import com.example.ecommerce.order.event.OrderPlacedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Component
public class OrderEventProducer {

    private static final Logger logger = LoggerFactory.getLogger(OrderEventProducer.class);

    private final KafkaTemplate<String, OrderPlacedEvent> kafkaTemplate;

    @Value("${app.kafka.topic.order-placed:order-placed-topic}")
    private String orderPlacedTopic;

    public OrderEventProducer(KafkaTemplate<String, OrderPlacedEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Publishes an OrderPlacedEvent asynchronously to Kafka topic.
     *
     * @param event order details and items to reserve
     */
    public void sendOrderPlacedEvent(OrderPlacedEvent event) {
        String key = event.getOrderNumber();
        logger.info("[Kafka Producer] Sending OrderPlacedEvent to topic: {} with key: {}", orderPlacedTopic, key);

        CompletableFuture<SendResult<String, OrderPlacedEvent>> future =
                kafkaTemplate.send(orderPlacedTopic, key, event);

        future.whenComplete((result, ex) -> {
            if (ex == null) {
                logger.info("[Kafka Producer] OrderPlacedEvent published successfully for orderNumber: {} at offset: {}",
                        key, result.getRecordMetadata().offset());
            } else {
                logger.error("[Kafka Producer] Failed to publish OrderPlacedEvent for orderNumber: {}. Error: {}",
                        key, ex.getMessage());
            }
        });
    }
}
