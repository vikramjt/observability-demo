package com.example.user.service;

import com.example.user.model.User;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final AtomicInteger activeSessions = new AtomicInteger(100);
    private final Random random = new Random();
    private final Map<String, User> users = new LinkedHashMap<>();

    public UserService(MeterRegistry meterRegistry) {
        // Custom gauge: active.sessions (random value 50-200)
        Gauge.builder("active.sessions", activeSessions, AtomicInteger::get)
            .description("Number of currently active user sessions")
            .register(meterRegistry);

        // Seed mock users
        users.put("user-1", new User("user-1", "alice",   "alice@example.com",   "Alice Smith",   "CUSTOMER"));
        users.put("user-2", new User("user-2", "bob",     "bob@example.com",     "Bob Jones",     "CUSTOMER"));
        users.put("user-3", new User("user-3", "charlie", "charlie@example.com", "Charlie Brown", "CUSTOMER"));
        users.put("user-4", new User("user-4", "diana",   "diana@example.com",   "Diana Prince",  "ADMIN"));
        users.put("user-5", new User("user-5", "eve",     "eve@example.com",     "Eve Wilson",    "CUSTOMER"));
    }

    @Scheduled(fixedRate = 5000)
    public void updateActiveSessions() {
        int sessions = 50 + random.nextInt(151); // 50-200
        activeSessions.set(sessions);
        log.debug("Active sessions updated to {}", sessions);
    }

    public Optional<User> getById(String id) {
        Optional<User> user = Optional.ofNullable(users.get(id));
        if (user.isPresent()) {
            log.info("User found id={} username={} role={}", id, user.get().getUsername(), user.get().getRole());
        } else {
            log.warn("User not found id={}", id);
        }
        return user;
    }
}
