package com.ecommerce.common.correlation;

import org.slf4j.MDC;

public final class CorrelationContext {
    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    private CorrelationContext() {}

    public static String get() {
        String id = MDC.get(MDC_KEY);
        return id == null ? "unknown" : id;
    }

    public static void set(String id) {
        MDC.put(MDC_KEY, id);
    }

    public static void clear() {
        MDC.remove(MDC_KEY);
    }
}
