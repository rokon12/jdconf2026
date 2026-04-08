package ca.bazlur.storeassistant.app;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class DemoStageFilter extends OncePerRequestFilter {

    private final FeatureFlagsProperties featureFlags;

    public DemoStageFilter(FeatureFlagsProperties featureFlags) {
        this.featureFlags = featureFlags;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        MDC.put("stage", featureFlags.getStage());
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove("stage");
        }
    }
}
