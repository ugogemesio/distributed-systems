package com.smartspace.notification.util;

import org.slf4j.MDC;
import reactor.core.publisher.Mono;

import java.util.function.Supplier;

public class TraceIdUtil {

    public static final String TRACE_ID_KEY = "traceId";

    private TraceIdUtil() {
        // util class
    }

    public static <T> Mono<T> withTraceId(String traceId, Mono<T> publisher) {
        return Mono.defer(() -> {
            MDC.put(TRACE_ID_KEY, traceId);
            return publisher.doFinally(signalType -> MDC.remove(TRACE_ID_KEY));
        });
    }

    public static Supplier<Void> clearMdc() {
        return () -> {
            MDC.remove(TRACE_ID_KEY);
            return null;
        };
    }
}
