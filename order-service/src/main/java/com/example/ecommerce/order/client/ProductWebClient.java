package com.example.ecommerce.order.client;

import com.example.ecommerce.order.client.dto.ProductDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * WebClient-based REST client for the Product Service.
 *
 * <p><b>Reactive Publisher/Subscriber model:</b></p>
 * <ul>
 *   <li>{@link #getProductById(Long)} returns a {@link Mono} — a Publisher that emits 0 or 1 item.</li>
 *   <li>{@link #getAllProducts(String, String)} returns a {@link Flux} — a Publisher that emits
 *       0..N items, one per product, as they are received from the Product Service.</li>
 * </ul>
 *
 * <p>No {@code .block()} is called here; the pipeline stays non-blocking end-to-end.
 * The actual <b>subscription</b> (i.e. triggering the HTTP call) happens in the
 * controller layer when Spring WebFlux subscribes to the returned Publisher.</p>
 */
@Component
public class ProductWebClient {

    private static final Logger logger = LoggerFactory.getLogger(ProductWebClient.class);

    private final WebClient webClient;

    @Value("${product.service.url:http://product-service}")
    private String productServiceUrl;

    public ProductWebClient(WebClient.Builder webClientBuilder,
                            @Value("${product.service.url:http://product-service}") String productServiceUrl) {
        this.webClient = webClientBuilder.baseUrl(productServiceUrl).build();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // GET /api/products/{id}  →  Mono<ProductDto>  (Publisher — emits 0 or 1)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns a cold {@link Mono} Publisher that — once subscribed — will make an
     * HTTP GET to the Product Service and emit exactly one {@link ProductDto}.
     *
     * @param productId the product ID to look up
     * @return {@code Mono<ProductDto>} Publisher; completes with an error signal on 404 / 5xx
     */
    public Mono<ProductDto> getProductById(Long productId) {
        logger.info("[Publisher] Building Mono for GET /api/products/{}", productId);

        return webClient.get()
                .uri("/api/products/{id}", productId)
                .retrieve()
                .onStatus(
                        status -> status.value() == 404,
                        response -> response.bodyToMono(String.class)
                                .map(body -> new RuntimeException("Product not found with id: " + productId))
                )
                .bodyToMono(ProductDto.class)
                // log subscription and each signal in the reactive pipeline
                .doOnSubscribe(sub -> logger.info("[Subscriber] Subscribed to getProductById({})", productId))
                .doOnNext(p  -> logger.info("[onNext]     Received product: id={}, name={}", p.getId(), p.getName()))
                .doOnError(e -> logger.error("[onError]    Error fetching product {}: {}", productId, e.getMessage()))
                .doOnSuccess(p -> logger.info("[onComplete] getProductById({}) completed", productId))
                .onErrorMap(WebClientResponseException.class,
                        ex -> new RuntimeException("Failed to fetch product " + productId
                                + ": " + ex.getResponseBodyAsString()))
                .onErrorMap(e -> !(e instanceof RuntimeException),
                        ex -> new RuntimeException("Product Service is currently unavailable."));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // GET /api/products[?category=&search=]  →  Flux<ProductDto>  (Publisher — emits 0..N)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns a cold {@link Flux} Publisher that — once subscribed — will make an
     * HTTP GET to the Product Service and emit one {@link ProductDto} per product
     * in the response list.
     *
     * <p>The pipeline is fully non-blocking: items flow from the HTTP response
     * through the Flux operator chain to the Subscriber (the controller) without
     * any thread blocking.</p>
     *
     * @param category optional category filter (null to omit)
     * @param search   optional keyword filter (null to omit)
     * @return {@code Flux<ProductDto>} Publisher
     */
    public Flux<ProductDto> getAllProducts(String category, String search) {
        logger.info("[Publisher] Building Flux for GET /api/products [category={}, search={}]",
                category, search);

        return webClient.get()
                .uri(uriBuilder -> {
                    uriBuilder.path("/api/products");
                    if (category != null && !category.isBlank()) uriBuilder.queryParam("category", category);
                    if (search   != null && !search.isBlank())   uriBuilder.queryParam("search",   search);
                    return uriBuilder.build();
                })
                .retrieve()
                .onStatus(
                        status -> status.is5xxServerError(),
                        response -> response.bodyToMono(String.class)
                                .map(body -> new RuntimeException("Product Service server error: " + body))
                )
                .bodyToFlux(ProductDto.class)                // ← Flux: emits each ProductDto as it arrives
                .doOnSubscribe(sub -> logger.info("[Subscriber] Subscribed to getAllProducts()"))
                .doOnNext(p  -> logger.info("[onNext]     Emitting product: id={}, name={}", p.getId(), p.getName()))
                .doOnError(e -> logger.error("[onError]    Error in getAllProducts(): {}", e.getMessage()))
                .doOnComplete(()-> logger.info("[onComplete] getAllProducts() stream finished"))
                .onErrorMap(WebClientResponseException.class,
                        ex -> new RuntimeException("Failed to fetch products: " + ex.getResponseBodyAsString()))
                .onErrorMap(e -> !(e instanceof RuntimeException),
                        ex -> new RuntimeException("Product Service is currently unavailable."));
    }
}

