package com.example.ecommerce.product.consumer;

import com.example.ecommerce.product.event.OrderItemEvent;
import com.example.ecommerce.product.event.OrderPlacedEvent;
import com.example.ecommerce.product.service.ProductService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderEventConsumer {

    private static final Logger logger = LoggerFactory.getLogger(OrderEventConsumer.class);

    private final ProductService productService;

    public OrderEventConsumer(ProductService productService) {
        this.productService = productService;
    }

    /**
     * Consumes OrderPlacedEvent from Kafka topic and deducts stock for each item.
     *
     * @param event order details and items
     */
    @KafkaListener(
            topics = "${app.kafka.topic.order-placed:order-placed-topic}",
            groupId = "${spring.kafka.consumer.group-id:product-service-group}"
    )
    public void handleOrderPlacedEvent(OrderPlacedEvent event) {
        logger.info("[Kafka Consumer] Received OrderPlacedEvent for order: {} (orderId: {}) by user: {}",
                event.getOrderNumber(), event.getOrderId(), event.getUsername());

        if (event.getItems() == null || event.getItems().isEmpty()) {
            logger.warn("[Kafka Consumer] No items found in OrderPlacedEvent for order: {}", event.getOrderNumber());
            return;
        }

        for (OrderItemEvent item : event.getItems()) {
            try {
                logger.info("[Kafka Consumer] Deducting stock for productId: {}, quantity: {}",
                        item.getProductId(), item.getQuantity());

                productService.deductStock(item.getProductId(), item.getQuantity());

                logger.info("[Kafka Consumer] Successfully updated stock for productId: {}", item.getProductId());
            } catch (Exception ex) {
                logger.error("[Kafka Consumer] Failed to deduct stock for productId: {}. Reason: {}",
                        item.getProductId(), ex.getMessage(), ex);
            }
        }
    }
}
