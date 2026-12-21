package com.example.dukapos.service;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@Primary
public class MpesaPaymentGateway implements PaymentGateway {

    @Autowired
    private Environment environment;

    @Value("${mpesa.daraja.consumer-key:dummy-key}")
    private String consumerKey;

    @Value("${mpesa.daraja.consumer-secret:dummy-secret}")
    private String consumerSecret;

    @Value("${mpesa.daraja.shortcode:174379}")
    private String shortcode;

    @Value("${mpesa.daraja.passkey:bfb279f9aa9bdbcf158e97dd71a467cd2e0c893059b10f78e6b72ada1ed2c919}")
    private String passkey;

    @Value("${mpesa.daraja.callback-base-url:https://api.dukapos.example.com}")
    private String callbackBaseUrl;

    @Value("${app.billing.webhookSecret:}")
    private String webhookSecret;

    @Value("${mpesa.daraja.env:sandbox}")
    private String env;

    private RestTemplate restTemplate = new RestTemplate();

    public void setRestTemplate(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @PostConstruct
    public void validateDarajaCredentials() {
        List<String> activeProfiles = Arrays.asList(environment.getActiveProfiles());
        boolean isDevOrTest = activeProfiles.contains("dev") || activeProfiles.contains("test");
        if (!isDevOrTest) {
            if ("dummy-key".equals(consumerKey) || consumerKey == null || consumerKey.isBlank() || consumerSecret == null || consumerSecret.isBlank() || shortcode == null || shortcode.isBlank() || passkey == null || passkey.isBlank()) {
                throw new IllegalStateException("Production environment requires real M-Pesa Daraja credentials (consumerKey, consumerSecret, shortcode, passkey)");
            }
            if (callbackBaseUrl == null || callbackBaseUrl.isBlank() || !callbackBaseUrl.startsWith("https://")) {
                throw new IllegalStateException("Production environment requires a secure HTTPS callbackBaseUrl starting with https://");
            }
            if (webhookSecret == null || webhookSecret.isBlank() || webhookSecret.trim().length() < 32) {
                throw new IllegalStateException("Production environment requires app.billing.webhookSecret with at least 32 characters");
            }
        }
    }

    private String getBaseUrl() {
        return "production".equalsIgnoreCase(env)
                ? "https://api.safaricom.co.ke"
                : "https://sandbox.safaricom.co.ke";
    }

    private String getAccessToken() {
        String auth = consumerKey + ":" + consumerSecret;
        String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes(StandardCharsets.UTF_8));

        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Basic " + encodedAuth);
        HttpEntity<String> entity = new HttpEntity<>(headers);

        String url = getBaseUrl() + "/oauth/v1/generate?grant_type=client_credentials";
        ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);

        if (response.getBody() != null && response.getBody().containsKey("access_token")) {
            return (String) response.getBody().get("access_token");
        }
        throw new RuntimeException("Failed to obtain M-Pesa access token from Daraja API");
    }

    public String buildCallbackUrl() {
        String baseUrl = callbackBaseUrl != null ? callbackBaseUrl.trim().replaceAll("/+$", "") : "https://api.dukapos.example.com";
        return baseUrl + "/api/v1/billing/webhooks/mpesa/" + (webhookSecret != null ? webhookSecret.trim() : "");
    }

    @Override
    public String initiateStkPush(String phoneNumber, BigDecimal amount, String reference) {
        List<String> activeProfiles = Arrays.asList(environment.getActiveProfiles());
        boolean isDevOrTest = activeProfiles.contains("dev") || activeProfiles.contains("test");

        if (isDevOrTest && "dummy-key".equals(consumerKey)) {
            return "ws_CO_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        }

        String token = getAccessToken();
        String timestamp = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(LocalDateTime.now());
        String password = Base64.getEncoder().encodeToString((shortcode + passkey + timestamp).getBytes(StandardCharsets.UTF_8));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Authorization", "Bearer " + token);

        Map<String, Object> body = new HashMap<>();
        body.put("BusinessShortCode", shortcode);
        body.put("Password", password);
        body.put("Timestamp", timestamp);
        body.put("TransactionType", "CustomerPayBillOnline");
        body.put("Amount", amount.intValue());
        body.put("PartyA", phoneNumber);
        body.put("PartyB", shortcode);
        body.put("PhoneNumber", phoneNumber);
        body.put("CallBackURL", buildCallbackUrl());
        body.put("AccountReference", reference);
        body.put("TransactionDesc", "Duka POS Subscription Renewal");

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
        String url = getBaseUrl() + "/mpesa/stkpush/v1/processrequest";

        ResponseEntity<Map> response = restTemplate.postForEntity(url, entity, Map.class);
        if (response.getBody() != null && response.getBody().containsKey("CheckoutRequestID")) {
            return (String) response.getBody().get("CheckoutRequestID");
        }
        throw new RuntimeException("Failed to initiate M-Pesa STK Push via Daraja API");
    }

    @Override
    public boolean queryStkStatus(String checkoutRequestId) {
        List<String> activeProfiles = Arrays.asList(environment.getActiveProfiles());
        boolean isDevOrTest = activeProfiles.contains("dev") || activeProfiles.contains("test");

        if (isDevOrTest && ("dummy-key".equals(consumerKey) || (checkoutRequestId != null && checkoutRequestId.startsWith("ws_CO_")))) {
            return checkoutRequestId != null && checkoutRequestId.startsWith("ws_CO_");
        }

        try {
            String token = getAccessToken();
            String timestamp = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(LocalDateTime.now());
            String password = Base64.getEncoder().encodeToString((shortcode + passkey + timestamp).getBytes(StandardCharsets.UTF_8));

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + token);

            Map<String, Object> body = new HashMap<>();
            body.put("BusinessShortCode", shortcode);
            body.put("Password", password);
            body.put("Timestamp", timestamp);
            body.put("CheckoutRequestID", checkoutRequestId);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
            String url = getBaseUrl() + "/mpesa/stkpushquery/v1/query";

            ResponseEntity<Map> response = restTemplate.postForEntity(url, entity, Map.class);
            if (response.getBody() != null) {
                Object resultCodeObj = response.getBody().get("ResultCode");
                if (resultCodeObj != null) {
                    return "0".equals(resultCodeObj.toString());
                }
            }
        } catch (Exception e) {
            // Query failed
        }
        return false;
    }
}
