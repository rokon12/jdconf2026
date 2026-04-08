package ca.bazlur.storeassistant.observability;

import org.slf4j.MDC;

public final class RequestCorrelation {

    public static final String HEADER_NAME = "X-Request-Id";
    public static final String ATTRIBUTE_NAME = RequestCorrelation.class.getName() + ".requestId";
    public static final String MDC_KEY = "requestId";

    private RequestCorrelation() {
    }

    public static String currentRequestId() {
        return MDC.get(MDC_KEY);
    }
}
