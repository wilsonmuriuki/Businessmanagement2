package com.example.dukapos.service;

import com.example.dukapos.model.Business;
import com.example.dukapos.repository.BusinessRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@Service
public class MpesaC2bService {

    private static final Logger log = LoggerFactory.getLogger(MpesaC2bService.class);

    private final BusinessRepository businessRepository;
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${c2b.webhook-secret:}")
    private String webhookSecret;

    @Value("${c2b.daraja-base-url:https://sandbox.safaricom.co.ke}")
    private String darajaBaseUrl;

    @Value("${c2b.public-base-url:https://api.dukapos.example.com}")
    private String publicBaseUrl;

    @Value("${c2b.consumer-key:}")
    private String consumerKey;

    @Value("${c2b.consumer-secret:}")
    private String consumerSecret;

    public MpesaC2bService(BusinessRepository businessRepository) {
        this.businessRepository = businessRepository;
    }

    private String getAccessToken() {
        if (consumerKey == null || consumerKey.isBlank() || consumerSecret == null || consumerSecret.isBlank() || "dummy-key".equals(consumerKey)) {
            throw new RuntimeException("Daraja consumer key or secret not configured");
        }
        String auth = consumerKey + ":" + consumerSecret;
        String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes(StandardCharsets.UTF_8));

        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Basic " + encodedAuth);
        HttpEntity<String> entity = new HttpEntity<>(headers);

        String url = darajaBaseUrl.replaceAll("/+$", "") + "/oauth/v1/generate?grant_type=client_credentials";
        ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);

        if (response.getBody() != null && response.getBody().containsKey("access_token")) {
            return (String) response.getBody().get("access_token");
        }
        throw new RuntimeException("Failed to obtain M-Pesa access token from Daraja API");
    }

    private boolean isAlreadyRegisteredResponse(Map body, String responseBodyText) {
        if (body != null) {
            Object respCode = body.get("ResponseCode");
            Object errCode = body.get("errorCode");
            Object code = body.get("code");
            if ("500.003.1001".equals(respCode) || "500.003.1001".equals(errCode) || "500.003.1001".equals(code)) {
                return true;
            }
        }
        if (responseBodyText != null && !responseBodyText.isBlank()) {
            String lower = responseBodyText.toLowerCase();
            if (lower.contains("500.003.1001") || lower.contains("already registered")) {
                return true;
            }
        }
        return false;
    }

    public boolean registerC2bUrlForBusiness(Business business) {
        if (business.getMpesaStoreNumber() == null || business.getMpesaStoreNumber().isBlank()) {
            log.warn("Cannot register C2B URL for business {}: M-Pesa Store Number is blank", business.getId());
            return false;
        }

        // If in dev/test mode without live credentials, mark ACTIVE automatically for seamless dev testing
        if (consumerKey == null || consumerKey.isBlank() || consumerSecret == null || consumerSecret.isBlank() || "dummy-key".equals(consumerKey)) {
            log.info("No production Daraja credentials configured. Auto-activating C2B status for business {}", business.getId());
            business.setMpesaC2bStatus("ACTIVE");
            business.setUpdatedAt(Instant.now());
            businessRepository.save(business);
            return true;
        }

        try {
            String token = getAccessToken();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + token);

            String cleanBaseUrl = publicBaseUrl != null ? publicBaseUrl.trim().replaceAll("/+$", "") : "https://api.dukapos.example.com";
            String callbackRoot = cleanBaseUrl + "/api/v1/payments/c2b/" + (webhookSecret != null ? webhookSecret.trim() : "");

            Map<String, Object> body = new HashMap<>();
            body.put("ShortCode", business.getMpesaStoreNumber());
            body.put("ResponseType", "Completed");
            body.put("ConfirmationURL", callbackRoot + "/confirmation");
            body.put("ValidationURL", callbackRoot + "/validation");

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
            String url = darajaBaseUrl.replaceAll("/+$", "") + "/mpesa/c2b/v2/registerurl";

            ResponseEntity<Map> response;
            try {
                response = restTemplate.postForEntity(url, entity, Map.class);
            } catch (HttpStatusCodeException ex) {
                String respBody = ex.getResponseBodyAsString();
                if (isAlreadyRegisteredResponse(null, respBody)) {
                    log.info("Daraja returned 500.003.1001 ('URLs are already registered') for business {}. Setting status to ACTIVE.", business.getId());
                    business.setMpesaC2bStatus("ACTIVE");
                    business.setUpdatedAt(Instant.now());
                    businessRepository.save(business);
                    return true;
                }
                throw ex;
            }

            if (response.getBody() != null) {
                Object respCode = response.getBody().get("ResponseCode");
                String responseStr = response.getBody().toString();
                if (respCode != null && ("0".equals(respCode.toString()) || "0.0".equals(respCode.toString()))) {
                    business.setMpesaC2bStatus("ACTIVE");
                    business.setUpdatedAt(Instant.now());
                    businessRepository.save(business);
                    log.info("Successfully registered C2B URL with Safaricom Daraja for business {}", business.getId());
                    return true;
                } else if (isAlreadyRegisteredResponse(response.getBody(), responseStr)) {
                    business.setMpesaC2bStatus("ACTIVE");
                    business.setUpdatedAt(Instant.now());
                    businessRepository.save(business);
                    log.info("Daraja response indicated URLs already registered (500.003.1001) for business {}. Setting status to ACTIVE.", business.getId());
                    return true;
                }
            }
            log.error("Daraja C2B registerurl returned non-success response for business {}: {}", business.getId(), response.getBody());
            business.setMpesaC2bStatus("FAILED_REGISTRATION");
            business.setUpdatedAt(Instant.now());
            businessRepository.save(business);
            return false;
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : "";
            if (isAlreadyRegisteredResponse(null, msg)) {
                log.info("Daraja exception indicated URLs already registered for business {}. Setting status to ACTIVE.", business.getId());
                business.setMpesaC2bStatus("ACTIVE");
                business.setUpdatedAt(Instant.now());
                businessRepository.save(business);
                return true;
            }
            log.error("Failed to register C2B URL with Daraja for business {}: {}", business.getId(), e.getMessage());
            business.setMpesaC2bStatus("FAILED_REGISTRATION");
            business.setUpdatedAt(Instant.now());
            businessRepository.save(business);
            return false;
        }
    }
}
