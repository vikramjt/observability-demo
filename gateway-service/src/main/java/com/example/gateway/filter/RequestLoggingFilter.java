package com.example.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Global Gateway filter that logs every incoming request with traceId.
 * In reactive context, traceId/spanId are propagated via Reactor context
 * and automatically added to MDC by Micrometer Tracing.
 */
@Component
public class RequestLoggingFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        long startTime = System.currentTimeMillis();
        ServerHttpRequest request = exchange.getRequest();
        String method = request.getMethod().name();
        String path   = request.getPath().value();
        String traceId = exchange.getRequest().getHeaders().getFirst("X-B3-TraceId");

        log.info("GATEWAY-REQUEST method={} path={} traceIdHeader={}", method, path, traceId);

        return chain.filter(exchange).doFinally(signal -> {
            long duration = System.currentTimeMillis() - startTime;
            int status = 0;
            if (exchange.getResponse().getStatusCode() != null) {
                status = exchange.getResponse().getStatusCode().value();
            }
            log.info("GATEWAY-RESPONSE method={} path={} status={} durationMs={}", method, path, status, duration);
        });
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
