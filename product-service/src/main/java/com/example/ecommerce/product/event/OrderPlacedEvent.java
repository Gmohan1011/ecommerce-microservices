package com.example.ecommerce.product.event;

import java.util.List;

public class OrderPlacedEvent {
    private Long orderId;
    private String orderNumber;
    private String username;
    private List<OrderItemEvent> items;

    public OrderPlacedEvent() {}

    public OrderPlacedEvent(Long orderId, String orderNumber, String username, List<OrderItemEvent> items) {
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.username = username;
        this.items = items;
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public void setOrderNumber(String orderNumber) {
        this.orderNumber = orderNumber;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public List<OrderItemEvent> getItems() {
        return items;
    }

    public void setItems(List<OrderItemEvent> items) {
        this.items = items;
    }
}
