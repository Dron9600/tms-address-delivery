package kz.tms.order;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Текущее время города. Доступно и в шаблонах: ${@orderClock.overdue(order)}. */
@Component("orderClock")
@RequiredArgsConstructor
public class OrderClock {

    private final Clock clock;

    public Instant instant() {
        return clock.instant();
    }

    public LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public boolean overdue(DeliveryOrder order) {
        return order.isOverdueAt(now());
    }
}
