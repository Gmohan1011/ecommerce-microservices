package com.example.ecommerce.order.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {

    /**
     * Load-balanced {@link WebClient.Builder} bean.
     *
     * <p>The {@code @LoadBalanced} annotation integrates with Spring Cloud
     * Load Balancer so that service names like {@code http://product-service}
     * are resolved via Eureka — identical to how the {@code @LoadBalanced}
     * {@code RestTemplate} works.</p>
     */
    @Bean
    @LoadBalanced
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder();
    }
}
