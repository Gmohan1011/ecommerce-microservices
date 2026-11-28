package com.example.ecommerce.product.config;

import com.example.ecommerce.product.entity.Product;
import com.example.ecommerce.product.repository.ProductRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class DataInitializer implements CommandLineRunner {

    private final ProductRepository productRepository;

    public DataInitializer(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public void run(String... args) {
        if (productRepository.count() == 0) {
            Product p1 = new Product(null, "MacBook Pro 16\"", "Apple M3 Pro chip, 36GB memory", new BigDecimal("2499.00"), 10, "Electronics", null);
            Product p2 = new Product(null, "Wireless Headphones", "Active noise cancellation", new BigDecimal("299.99"), 25, "Electronics", null);
            Product p3 = new Product(null, "Ergonomic Office Chair", "Mesh back lumbar support", new BigDecimal("349.50"), 15, "Furniture", null);

            productRepository.saveAll(List.of(p1, p2, p3));
        }
    }
}
