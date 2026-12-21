package com.example.dukapos.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;
import java.util.UUID;

@Component
public class SubscriptionAccessInterceptor implements HandlerInterceptor {

    private final SubscriptionAccessGuard accessGuard;

    public SubscriptionAccessInterceptor(SubscriptionAccessGuard accessGuard) {
        this.accessGuard = accessGuard;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();
        String method = request.getMethod();

        // Exact exclusions for paywall & shop switching
        if ("GET".equalsIgnoreCase(method) && uri.matches("^/api/v1/businesses/?$")) {
            return true;
        }
        if ("GET".equalsIgnoreCase(method) && uri.matches("^/api/v1/businesses/[^/]+$")) {
            return true;
        }
        if ("GET".equalsIgnoreCase(method) && uri.matches("^/api/v1/businesses/[^/]+/subscription$")) {
            return true;
        }
        if ("POST".equalsIgnoreCase(method) && uri.matches("^/api/v1/businesses/[^/]+/subscription/renew$")) {
            return true;
        }

        @SuppressWarnings("unchecked")
        Map<String, String> pathVariables = (Map<String, String>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (pathVariables != null && pathVariables.containsKey("businessId")) {
            String bIdStr = pathVariables.get("businessId");
            UUID businessId;
            try {
                businessId = UUID.fromString(bIdStr);
            } catch (IllegalArgumentException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid business ID format: " + bIdStr);
            }

            if ("GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method) || "OPTIONS".equalsIgnoreCase(method)) {
                accessGuard.verifyReadAccess(businessId);
            } else {
                accessGuard.verifyWriteAccess(businessId);
            }
        }

        return true;
    }
}
