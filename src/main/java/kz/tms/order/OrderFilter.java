package kz.tms.order;

import jakarta.persistence.criteria.Predicate;
import lombok.Data;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Фильтры доски диспетчера. Пустое поле не ограничивает выборку. */
@Data
public class OrderFilter {

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate date;
    private OrderStatus status;
    private Long courierId;
    private boolean overdue;
    private boolean withoutCode;

    public Specification<DeliveryOrder> toSpecification(LocalDateTime now) {
        return (order, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (date != null) {
                conditions.add(cb.equal(order.get("deliveryDate"), date));
            }
            if (status != null) {
                conditions.add(cb.equal(order.get("status"), status));
            }
            if (courierId != null) {
                conditions.add(cb.equal(order.get("courier").get("id"), courierId));
            }
            if (withoutCode) {
                conditions.add(cb.isTrue(order.get("deliveredWithoutCode")));
            }
            if (overdue) {
                LocalDate today = now.toLocalDate();
                List<TimeSlot> endedToday = Stream.of(TimeSlot.values()).filter(s -> s.endedBy(today, now)).toList();
                Predicate slotEnded = cb.lessThan(order.get("deliveryDate"), today);
                if (!endedToday.isEmpty()) {
                    slotEnded = cb.or(slotEnded,
                            cb.and(cb.equal(order.get("deliveryDate"), today), order.get("timeSlot").in(endedToday)));
                }
                conditions.add(slotEnded);
                conditions.add(order.get("status").in(OrderStatus.UNFINISHED));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }

    public static OrderFilter byStatus(OrderStatus status) {
        OrderFilter filter = new OrderFilter();
        filter.setStatus(status);
        return filter;
    }

    public static OrderFilter onlyOverdue() {
        OrderFilter filter = new OrderFilter();
        filter.setOverdue(true);
        return filter;
    }
}
