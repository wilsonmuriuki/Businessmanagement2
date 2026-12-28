package com.example.dukapos.service;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.*;

public class AnalyticsServiceTest {

    @Test
    void testTodayCutoffStartsAtMidnightNairobiTime() {
        AnalyticsService service = new AnalyticsService(null, null, null);
        Instant cutoff = service.getCutoff(1);

        ZonedDateTime nairobiNow = ZonedDateTime.now(ZoneId.of("Africa/Nairobi"));
        Instant expectedMidnight = nairobiNow.toLocalDate().atStartOfDay(ZoneId.of("Africa/Nairobi")).toInstant();

        assertEquals(expectedMidnight, cutoff, "Today cutoff must start at midnight Africa/Nairobi time");
    }
}
