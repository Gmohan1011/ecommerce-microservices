package com.example.ecommerce.order.client;

// ─────────────────────────────────────────────────────────────────────────────
// OpenFeign client — COMMENTED OUT (replaced by WebClient in ProductWebClient)
// Uncomment this interface and re-enable @EnableFeignClients in
// OrderServiceApplication to switch back to OpenFeign.
// ─────────────────────────────────────────────────────────────────────────────

//import com.example.ecommerce.order.client.dto.ProductDto;
//import org.springframework.cloud.openfeign.FeignClient;
//import org.springframework.web.bind.annotation.GetMapping;
//import org.springframework.web.bind.annotation.PathVariable;
//
///**
// * OpenFeign declarative REST client for the Product Service.
// *
// * <p>The {@code name} attribute resolves "product-service" via Eureka (service discovery),
// * so no hard-coded URL is needed.  Spring Cloud Load Balancer automatically picks an
// * available instance behind the scenes.</p>
// */
//@FeignClient(name = "product-service", path = "/api/products")
//public interface ProductFeignClient {
//
//    /**
//     * GET /api/products/{id}
//     * Fetch a single product by its ID from the Product Service.
//     *
//     * @param id the product ID
//     * @return the product details as a {@link ProductDto}
//     */
//    @GetMapping("/{id}")
//    ProductDto getProductById(@PathVariable("id") Long id);
//}
