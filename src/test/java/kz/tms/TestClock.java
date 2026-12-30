package kz.tms;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Часы, которые переводит тест. */
public class TestClock extends Clock {

    private static final ZoneId ZONE = ZoneId.of("Asia/Almaty");

    private Instant now = Instant.EPOCH;

    public void set(LocalDateTime cityTime) {
        now = cityTime.atZone(ZONE).toInstant();
    }

    @Override
    public ZoneId getZone() {
        return ZONE;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return Clock.fixed(now, zone);
    }

    @Override
    public Instant instant() {
        return now;
    }
}
