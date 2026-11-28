package com.example.ecommerce.order.service;

// import com.example.ecommerce.order.client.ProductFeignClient; // OpenFeign — commented out (using WebClient now)
import com.example.ecommerce.order.client.ProductServiceClient;
import com.example.ecommerce.order.client.ProductWebClient;
import com.example.ecommerce.order.client.dto.ProductDto;
import com.example.ecommerce.order.dto.OrderItemRequest;
import com.example.ecommerce.order.dto.OrderItemResponse;
import com.example.ecommerce.order.dto.OrderRequest;
import com.example.ecommerce.order.dto.OrderResponse;
import com.example.ecommerce.order.entity.Order;
import com.example.ecommerce.order.entity.OrderItem;
import com.example.ecommerce.order.entity.OrderStatus;
import com.example.ecommerce.order.event.OrderItemEvent;
import com.example.ecommerce.order.event.OrderPlacedEvent;
import com.example.ecommerce.order.producer.OrderEventProducer;
import com.example.ecommerce.order.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import reactor.core.publisher.Flux;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    // private final ProductFeignClient productFeignClient; // OpenFeign — commented out (using WebClient now)
    private final ProductWebClient productWebClient;         // WebClient — used for GET product by id
    private final ProductServiceClient productServiceClient; // RestTemplate — synchronous fallback
    private final OrderEventProducer orderEventProducer;     // Kafka Producer — publishes OrderPlacedEvent

    public OrderService(OrderRepository orderRepository,
                        // ProductFeignClient productFeignClient,  // uncomment to switch back to OpenFeign
                        ProductWebClient productWebClient,
                        ProductServiceClient productServiceClient,
                        OrderEventProducer orderEventProducer) {
        this.orderRepository = orderRepository;
        // this.productFeignClient = productFeignClient;
        this.productWebClient = productWebClient;
        this.productServiceClient = productServiceClient;
        this.orderEventProducer = orderEventProducer;
    }

    /**
     * Create order.
     * <ul>
     *   <li>Uses <b>WebClient</b> ({@link ProductWebClient}) to fetch product details by ID.</li>
     *   <li>Publishes <b>OrderPlacedEvent</b> to <b>Kafka</b>; consumed by Product Service to deduct stock asynchronously.</li>
     * </ul>
     */
    @Transactional
    public OrderResponse createOrder(String username, OrderRequest request, String authHeader) {
        Order order = new Order();
        order.setUsername(username);
        order.setShippingAddress(request.getShippingAddress());
        order.setOrderDate(LocalDateTime.now());
        order.setStatus(OrderStatus.PENDING);
        order.setOrderNumber("ORD-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase());

        BigDecimal totalAmount = BigDecimal.ZERO;
        List<OrderItem> items = new ArrayList<>();

        for (OrderItemRequest itemReq : request.getItems()) {

            // // 1. [RestTemplate] Fetch product snapshot
            // ProductDto product = productServiceClient.getProductById(itemReq.getProductId());

            // // 1. [OpenFeign] Fetch product details (commented out — replaced by WebClient)
            // ProductDto product = productFeignClient.getProductById(itemReq.getProductId());

            // 1. Fetch product details via WebClient (GET /api/products/{id}) - subscribe/block synchronously for order creation
            ProductDto product = productWebClient.getProductById(itemReq.getProductId()).block();
            if (product == null) {
                throw new RuntimeException("Product not found with id: " + itemReq.getProductId());
            }

            if (product.getStockQuantity() < itemReq.getQuantity()) {
                throw new RuntimeException("Insufficient stock for product: " + product.getName() +
                        ". Available: " + product.getStockQuantity() + ", Requested: " + itemReq.getQuantity());
            }

            // 2. Synchronous HTTP stock deduction via RestTemplate (commented out in favor of Kafka event)
            // productServiceClient.deductStock(product.getId(), itemReq.getQuantity(), authHeader);

            // 3. Compute price & subtotal
            BigDecimal unitPrice = product.getPrice();
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(itemReq.getQuantity()));
            totalAmount = totalAmount.add(subtotal);

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProductId(product.getId());
            orderItem.setProductName(product.getName());
            orderItem.setQuantity(itemReq.getQuantity());
            orderItem.setUnitPrice(unitPrice);
            orderItem.setSubtotal(subtotal);

            items.add(orderItem);
        }

        order.setTotalAmount(totalAmount);
        order.setOrderItems(items);

        Order saved = orderRepository.save(order);

        // 4. Publish OrderPlacedEvent via Kafka for asynchronous stock deduction in Product Service
        List<OrderItemEvent> eventItems = saved.getOrderItems().stream()
                .map(item -> new OrderItemEvent(item.getProductId(), item.getQuantity()))
                .collect(Collectors.toList());

        OrderPlacedEvent event = new OrderPlacedEvent(
                saved.getId(),
                saved.getOrderNumber(),
                saved.getUsername(),
                eventItems
        );
        orderEventProducer.sendOrderPlacedEvent(event);

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getUserOrders(String username) {
        return orderRepository.findByUsernameOrderByOrderDateDesc(username).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id, String username, boolean isAdmin) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found with id: " + id));

        if (!isAdmin && !order.getUsername().equals(username)) {
            throw new RuntimeException("Unauthorized to view this order");
        }
        return mapToResponse(order);
    }

    @Transactional
    public OrderResponse cancelOrder(Long id, String username, boolean isAdmin, String authHeader) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found with id: " + id));

        if (!isAdmin && !order.getUsername().equals(username)) {
            throw new RuntimeException("Unauthorized to cancel this order");
        }
        if (order.getStatus() == OrderStatus.DELIVERED) {
            throw new RuntimeException("Cannot cancel an already delivered order");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new RuntimeException("Order is already cancelled");
        }

        // Restore stock via RestTemplate (passes auth header)
        for (OrderItem item : order.getOrderItems()) {
            productServiceClient.restoreStock(item.getProductId(), item.getQuantity(), authHeader);
        }

        order.setStatus(OrderStatus.CANCELLED);
        return mapToResponse(orderRepository.save(order));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAllByOrderByOrderDateDesc().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public OrderResponse updateOrderStatus(Long id, OrderStatus status) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Order not found with id: " + id));
        order.setStatus(status);
        return mapToResponse(orderRepository.save(order));
    }

    /**
     * Fetch all products from the Product Service as a reactive stream.
     *
     * <p><b>Publisher/Subscriber:</b> This method returns a {@link Flux}
     * (the Publisher). No network call is made yet — the HTTP request fires only when a
     * Subscriber attaches (i.e. when the controller's response pipeline subscribes).</p>
     *
     * <p>Operators applied to the stream before it reaches the Subscriber:</p>
     * <ul>
     *   <li>{@code filter}  — strips products with null price</li>
     *   <li>{@code map}     — placeholder for any DTO transformation</li>
     *   <li>{@code sort}    — orders by product name alphabetically (A→Z)</li>
     * </ul>
     *
     * @param category optional category filter (null = no filter)
     * @param search   optional keyword filter  (null = no filter)
     * @return {@code Flux<ProductDto>} Publisher — subscriber triggers the HTTP call
     */
    public Flux<ProductDto> getAllProductsFromProductService(String category, String search) {
        return productWebClient.getAllProducts(category, search)
                // --- intermediate operators (transform before Subscriber receives data) ---
                .filter(p -> p.getPrice() != null)           // skip items with no price
                .map(p -> p)                                  // placeholder for any DTO transform
                .sort(Comparator.comparing(ProductDto::getName, String.CASE_INSENSITIVE_ORDER)); // sort A→Z
    }

    private OrderResponse mapToResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getOrderItems().stream()
                .map(i -> new OrderItemResponse(
                        i.getId(),
                        i.getProductId(),
                        i.getProductName(),
                        i.getQuantity(),
                        i.getUnitPrice(),
                        i.getSubtotal()
                ))
                .collect(Collectors.toList());

        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getUsername(),
                order.getOrderDate(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getShippingAddress(),
                itemResponses
        );
    }
}

