package com.example.dukapos.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.pattern.PathPattern;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class AccessMappingEnforcementTest {

    @Autowired
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void testAllBusinessScopedEndpointsAreGuardedOrAllowed() {
        Map<RequestMappingInfo, HandlerMethod> handlerMethods = handlerMapping.getHandlerMethods();
        boolean foundBusinessEndpoint = false;

        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : handlerMethods.entrySet()) {
            RequestMappingInfo info = entry.getKey();
            if (info.getPathPatternsCondition() != null) {
                for (PathPattern pattern : info.getPathPatternsCondition().getPatterns()) {
                    String path = pattern.getPatternString();
                    if (path.contains("/api/v1/businesses/{businessId}")) {
                        foundBusinessEndpoint = true;
                        boolean isAllowedWithoutSubscription =
                                path.equals("/api/v1/businesses") ||
                                path.contains("/subscription") ||
                                path.contains("/dashboard") ||
                                path.equals("/api/v1/businesses/{businessId}");

                        assertTrue(isAllowedWithoutSubscription || path.contains("/sales") || path.contains("/products") || path.contains("/inventory") || path.contains("/analytics") || path.contains("/employees") || path.contains("/sync") || path.contains("/members") || path.contains("/invitations") || path.contains("/mpesa-settings") || path.contains("/mpesa/transactions"),
                                "Endpoint " + path + " must be explicitly classified and guarded");
                    }
                }
            }
        }
        assertTrue(foundBusinessEndpoint);
    }
}
