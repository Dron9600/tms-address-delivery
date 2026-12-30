package kz.tms.report;

import kz.tms.order.FailureReason;
import kz.tms.order.TimeSlot;

import java.time.Instant;
import java.time.LocalDate;

/** Одна попытка вручения: исходный факт для отчёта. */
public record ReportRow(Long courierId, String courierName, int attemptNo, LocalDate plannedDate, TimeSlot plannedSlot,
                        boolean delivered, FailureReason reason, Instant finishedAt) {
}
