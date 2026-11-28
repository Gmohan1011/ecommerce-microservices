package com.example.ecommerce.order.client;

import com.example.ecommerce.order.client.dto.ProductDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

@Component
public class ProductServiceClient {

    private static final Logger logger = LoggerFactory.getLogger(ProductServiceClient.class);

    private final RestTemplate restTemplate;

    @Value("${product.service.url:http://product-service}")
    private String productServiceUrl;

    public ProductServiceClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * Retrieve product information from Product Service using RestTemplate
     */
    public ProductDto getProductById(Long productId) {
        String url = productServiceUrl + "/api/products/" + productId;
        logger.info("Calling Product Service via RestTemplate: GET {}", url);

        try {
            return restTemplate.getForObject(url, ProductDto.class);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new RuntimeException("Product not found with id: " + productId);
        } catch (Exception ex) {
            logger.error("Error communicating with Product Service at {}: {}", url, ex.getMessage());
            throw new RuntimeException("Product Service is currently unavailable. Please try again later.");
        }
    }

    /**
     * Deduct stock in Product Service using RestTemplate
     */
    public void deductStock(Long productId, int quantity, String authHeader) {
        String url = productServiceUrl + "/api/products/" + productId + "/deduct-stock?quantity=" + quantity;
        logger.info("Calling Product Service via RestTemplate: PUT {}", url);

        HttpHeaders headers = new HttpHeaders();
        if (authHeader != null && !authHeader.isBlank()) {
            headers.set("Authorization", authHeader);
        }
        HttpEntity<Void> requestEntity = new HttpEntity<>(headers);

        try {
            restTemplate.exchange(url, HttpMethod.PUT, requestEntity, ProductDto.class);
        } catch (HttpClientErrorException ex) {
            logger.error("Product Service returned error: status={}, body={}", ex.getStatusCode(), ex.getResponseBodyAsString());
            throw new RuntimeException("Failed to reserve stock: " + ex.getResponseBodyAsString());
        } catch (Exception ex) {
            logger.error("Error communicating with Product Service: {}", ex.getMessage());
            throw new RuntimeException("Product Service unavailable for stock deduction.");
        }
    }

    /**
     * Restore stock in Product Service using RestTemplate (e.g. on order cancellation)
     */
    public void restoreStock(Long productId, int quantity, String authHeader) {
        String url = productServiceUrl + "/api/products/" + productId + "/restore-stock?quantity=" + quantity;
        logger.info("Calling Product Service via RestTemplate: PUT {}", url);

        HttpHeaders headers = new HttpHeaders();
        if (authHeader != null && !authHeader.isBlank()) {
            headers.set("Authorization", authHeader);
        }
        HttpEntity<Void> requestEntity = new HttpEntity<>(headers);

        try {
            restTemplate.exchange(url, HttpMethod.PUT, requestEntity, ProductDto.class);
        } catch (Exception ex) {
            logger.error("Error restoring stock in Product Service: {}", ex.getMessage());
            // Log but don't prevent order cancellation
        }
    }
}
