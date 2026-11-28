package com.example.ecommerce.order.controller;

import com.example.ecommerce.order.client.dto.ProductDto;
import com.example.ecommerce.order.dto.OrderRequest;
import com.example.ecommerce.order.dto.OrderResponse;
import com.example.ecommerce.order.dto.OrderStatusUpdateRequest;
import com.example.ecommerce.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            Authentication authentication,
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @Valid @RequestBody OrderRequest request) {
        String username = authentication.getName();
        OrderResponse response = orderService.createOrder(username, request, authHeader);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/my-orders")
    public ResponseEntity<List<OrderResponse>> getMyOrders(Authentication authentication) {
        return ResponseEntity.ok(orderService.getUserOrders(authentication.getName()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getOrderById(@PathVariable Long id, Authentication authentication) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return ResponseEntity.ok(orderService.getOrderById(id, authentication.getName(), isAdmin));
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(
            @PathVariable Long id,
            Authentication authentication,
            @RequestHeader(value = "Authorization", required = false) String authHeader) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return ResponseEntity.ok(orderService.cancelOrder(id, authentication.getName(), isAdmin, authHeader));
    }

    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<OrderResponse>> getAllOrders() {
        return ResponseEntity.ok(orderService.getAllOrders());
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<OrderResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody OrderStatusUpdateRequest request) {
        return ResponseEntity.ok(orderService.updateOrderStatus(id, request.getStatus()));
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  Publisher / Subscriber endpoints for products
    //
    //  Publisher  : ProductWebClient.getAllProducts() → Flux<ProductDto>
    //               (cold publisher — HTTP call fires only when subscribed)
    //
    //  Subscriber : Spring WebFlux subscribes automatically when it writes
    //               the response — no manual .subscribe() / .block() needed.
    //
    //  Two flavours are exposed:
    //    1. /products/stream  — Server-Sent Events (true push; subscriber sees items one-by-one)
    //    2. /products         — JSON array       (subscriber waits for all items, then receives)
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * GET /api/orders/products/stream
     *
     * <p><b>Subscriber (SSE / push stream):</b> Spring WebFlux acts as the Subscriber.
     * As each {@link ProductDto} is emitted by the {@code Flux} Publisher, it is
     * immediately pushed to the HTTP client as a Server-Sent Event — the client does not
     * wait for all items before receiving the first one.</p>
     *
     * <p>Produces {@code text/event-stream} — open in browser or use:</p>
     * <pre>curl -N -H "Authorization: Bearer &lt;token&gt;" http://localhost:8083/api/orders/products/stream</pre>
     *
     * @param category optional category filter
     * @param search   optional keyword filter
     * @return {@code Flux<ProductDto>} — WebFlux subscribes and streams each item as SSE
     */
    @GetMapping(value = "/products/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ProductDto> streamAllProducts(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String search) {
        // The Flux returned here IS the Publisher.
        // Spring WebFlux (Subscriber) subscribes to it and writes each emitted
        // ProductDto as a Server-Sent Event to the HTTP response.
        return orderService.getAllProductsFromProductService(category, search);
    }

    /**
     * GET /api/orders/products
     *
     * <p><b>Subscriber (collected JSON array):</b> The {@code Flux} Publisher is
     * subscribed to by Spring WebFlux, which collects every emitted item into a
     * {@code List} and then writes the full JSON array once the Flux completes.</p>
     *
     * <p>Use this when the client expects a standard JSON array response.</p>
     *
     * @param category optional category filter
     * @param search   optional keyword filter
     * @return {@code Flux<ProductDto>} serialised as a JSON array by WebFlux
     */
    @GetMapping(value = "/products", produces = MediaType.APPLICATION_JSON_VALUE)
    public Flux<ProductDto> getAllProducts(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String search) {
        // Same Publisher; Spring WebFlux subscribes here too — but because the
        // produces type is JSON (not SSE), it buffers all items into a JSON array.
        return orderService.getAllProductsFromProductService(category, search);
    }
}
