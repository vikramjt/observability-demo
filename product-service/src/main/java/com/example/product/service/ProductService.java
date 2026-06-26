package com.example.product.service;

import com.example.product.model.Product;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final MeterRegistry meterRegistry;
    private final Timer productLookupTimer;

    private final Map<String, Product> catalog = new LinkedHashMap<>();

    public ProductService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;

        // Custom timer: product.lookup.duration
        this.productLookupTimer = Timer.builder("product.lookup.duration")
            .description("Time taken to look up a product")
            .register(meterRegistry);

        // Seed product catalog
        catalog.put("prod-1", new Product("prod-1", "Wireless Headphones",  "Electronics", 29.99,  150));
        catalog.put("prod-2", new Product("prod-2", "Mechanical Keyboard",  "Electronics", 89.99,  75));
        catalog.put("prod-3", new Product("prod-3", "4K Monitor",           "Electronics", 499.99, 30));
        catalog.put("prod-4", new Product("prod-4", "USB-C Hub",            "Accessories", 39.99,  200));
        catalog.put("prod-5", new Product("prod-5", "Laptop Stand",         "Accessories", 49.99,  120));
        catalog.put("prod-6", new Product("prod-6", "Webcam HD",            "Electronics", 79.99,  60));
    }

    public List<Product> getAll() {
        log.info("Listing all {} products", catalog.size());
        return new ArrayList<>(catalog.values());
    }

    public Optional<Product> getById(String id) {
        return productLookupTimer.record(() -> {
            Optional<Product> product = Optional.ofNullable(catalog.get(id));

            // Custom counter: product.views.total (tagged by productId)
            Counter.builder("product.views.total")
                .description("Total number of product views")
                .tag("productId", id)
                .register(meterRegistry)
                .increment();

            if (product.isPresent()) {
                log.info("Product found id={} name={} stock={}", id, product.get().getName(), product.get().getStockLevel());
            } else {
                log.warn("Product not found id={}", id);
            }
            return product;
        });
    }
}
