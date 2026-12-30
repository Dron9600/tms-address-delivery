package kz.tms.order;

import java.time.Instant;
import java.time.LocalDate;

/** Попытка вручения для карточки: без содержимого фото, чтобы не загружать его зря. */
public record AttemptView(int attemptNo, LocalDate plannedDate, TimeSlot plannedSlot, boolean delivered,
                          FailureReason reason, String comment, String acceptedBy, String photoType,
                          Instant finishedAt, String courierName) {
}
