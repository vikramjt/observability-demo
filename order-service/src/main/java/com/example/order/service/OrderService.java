package com.example.order.service;

import com.example.order.model.CreateOrderRequest;
import com.example.order.model.Order;
import io.micrometer.tracing.Tracer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final WebClient webClient;
    private final Tracer tracer;
    private final Random random = new Random();

    private final Map<String, Order> store = new ConcurrentHashMap<>();

    public OrderService(WebClient webClient, Tracer tracer) {
        this.webClient = webClient;
        this.tracer   = tracer;
        // Seed mock orders
        store.put("order-001", new Order("order-001", "user-1", "prod-1", 2, "COMPLETED", LocalDateTime.now().minusDays(2), 59.98));
        store.put("order-002", new Order("order-002", "user-2", "prod-3", 1, "SHIPPED",   LocalDateTime.now().minusDays(1), 149.99));
        store.put("order-003", new Order("order-003", "user-3", "prod-2", 3, "PENDING",   LocalDateTime.now().minusHours(3), 89.97));
    }

    public List<Order> getAll() {
        return new ArrayList<>(store.values());
    }

    public Optional<Order> getById(String id) {
        return Optional.ofNullable(store.get(id));
    }

    public Order createOrder(CreateOrderRequest req) throws InterruptedException {
        String currentTraceId = tracer.currentSpan() != null
            ? tracer.currentSpan().context().traceId() : "N/A";

        // Simulate random latency 50-300 ms
        int latency = 50 + random.nextInt(251);
        log.info("Processing order userId={} productId={} qty={} simulatedLatencyMs={} traceId={}",
            req.getUserId(), req.getProductId(), req.getQuantity(), latency, currentTraceId);
        Thread.sleep(latency);

        // Simulate 10% failure
        if (random.nextInt(10) == 0) {
            log.error("Simulated order processing failure userId={} productId={} traceId={}",
                req.getUserId(), req.getProductId(), currentTraceId);
            throw new RuntimeException("Simulated order processing failure - random 10% failure triggered");
        }

        String orderId = "order-" + UUID.randomUUID().toString().substring(0, 8);

        // ── Call product-service to check stock ──
        try {
            String product = webClient.get()
                .uri("http://product-service:8082/products/" + req.getProductId())
                .retrieve()
                .bodyToMono(String.class)
                .block();
            log.info("Stock check OK orderId={} productId={} response={}", orderId, req.getProductId(),
                product != null ? product.substring(0, Math.min(80, product.length())) : "null");
        } catch (Exception e) {
            log.warn("Could not check stock orderId={} productId={} error={}", orderId, req.getProductId(), e.getMessage());
        }

        // ── Call user-service to get user details ──
        try {
            String user = webClient.get()
                .uri("http://user-service:8083/users/" + req.getUserId())
                .retrieve()
                .bodyToMono(String.class)
                .block();
            log.info("User lookup OK orderId={} userId={}", orderId, req.getUserId());
        } catch (Exception e) {
            log.warn("Could not get user details orderId={} userId={} error={}", orderId, req.getUserId(), e.getMessage());
        }

        double price = 29.99 * req.getQuantity();
        Order order = new Order(orderId, req.getUserId(), req.getProductId(),
            req.getQuantity(), "CREATED", LocalDateTime.now(), price);
        store.put(orderId, order);

        // ── Call notification-service ──
        try {
            Map<String, String> notif = Map.of(
                "orderId", orderId,
                "userId",  req.getUserId(),
                "type",    "ORDER_CONFIRMATION",
                "message", String.format("Your order %s for product %s has been created.", orderId, req.getProductId())
            );
            webClient.post()
                .uri("http://notification-service:8084/notifications")
                .bodyValue(notif)
                .retrieve()
                .bodyToMono(String.class)
                .block();
            log.info("Notification sent orderId={} userId={}", orderId, req.getUserId());
        } catch (Exception e) {
            log.warn("Could not send notification orderId={} error={}", orderId, e.getMessage());
        }

        log.info("Order created successfully orderId={} userId={} productId={} totalPrice={}",
            orderId, req.getUserId(), req.getProductId(), price);
        return order;
    }
}
