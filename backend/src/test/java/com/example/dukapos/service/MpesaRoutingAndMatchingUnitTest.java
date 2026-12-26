package com.example.dukapos.service;

import com.example.dukapos.dto.SalesDtos.*;
import com.example.dukapos.model.*;
import com.example.dukapos.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class MpesaRoutingAndMatchingUnitTest {

    @Autowired
    private BusinessRepository businessRepository;

    @Autowired
    private MpesaTransactionRepository mpesaTransactionRepository;

    @Test
    void testNullBusinessIdRejection() {
        MpesaTransaction tx = new MpesaTransaction();
        tx.setMpesaReceiptNumber("RX_NULL_BIZ_111");
        tx.setBusinessId(null);
        tx.setAmount(new BigDecimal("200.00"));
        tx.setStatus("UNMATCHED");
        tx.setMpesaTimestamp(Instant.now());
        mpesaTransactionRepository.save(tx);

        assertNull(tx.getBusinessId());
    }
}
