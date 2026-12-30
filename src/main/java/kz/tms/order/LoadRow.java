package kz.tms.order;

import java.time.LocalDate;

public record LoadRow(Long courierId, LocalDate date, TimeSlot slot, long count) {
}
