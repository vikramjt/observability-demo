package com.example.notification.service;

import com.example.notification.model.NotificationRequest;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final MeterRegistry meterRegistry;

    public NotificationService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public void send(NotificationRequest request) throws InterruptedException {
        log.info("Sending notification type={} orderId={} userId={}",
            request.getType(), request.getOrderId(), request.getUserId());

        // Simulate email sending delay
        Thread.sleep(200);

        // Custom counter: notifications.sent.total (tagged by type)
        String type = request.getType() != null ? request.getType() : "UNKNOWN";
        Counter.builder("notifications.sent.total")
            .description("Total number of notifications sent")
            .tag("type", type)
            .register(meterRegistry)
            .increment();

        log.info("Notification delivered type={} orderId={} userId={} message={}",
            type, request.getOrderId(), request.getUserId(), request.getMessage());
    }
}
