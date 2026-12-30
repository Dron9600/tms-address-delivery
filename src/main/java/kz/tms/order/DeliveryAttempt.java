package kz.tms.order;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import kz.tms.user.User;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

/** Факт приезда к получателю. План копируется из заявки: при переносе он в ней меняется. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DeliveryAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private DeliveryOrder order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "courier_id")
    private User courier;

    private int attemptNo;
    private LocalDate plannedDate;

    @Enumerated(EnumType.STRING)
    private TimeSlot plannedSlot;

    private boolean delivered;

    @Enumerated(EnumType.STRING)
    private FailureReason reason;

    private String comment;
    private String acceptedBy;
    private byte[] photo;
    private String photoType;
    private Instant finishedAt;

    private DeliveryAttempt(DeliveryOrder order, boolean delivered, Instant finishedAt) {
        this.order = order;
        this.courier = order.getCourier();
        this.attemptNo = order.getFailedAttempts() + 1;
        this.plannedDate = order.getDeliveryDate();
        this.plannedSlot = order.getTimeSlot();
        this.delivered = delivered;
        this.finishedAt = finishedAt;
    }

    static DeliveryAttempt byCode(DeliveryOrder order, Instant at) {
        return new DeliveryAttempt(order, true, at);
    }

    static DeliveryAttempt withPhoto(DeliveryOrder order, String acceptedBy, Photo photo, Instant at) {
        DeliveryAttempt attempt = new DeliveryAttempt(order, true, at);
        attempt.acceptedBy = acceptedBy;
        attempt.photo = photo.content();
        attempt.photoType = photo.type();
        return attempt;
    }

    static DeliveryAttempt failed(DeliveryOrder order, FailureReason reason, String comment, Instant at) {
        DeliveryAttempt attempt = new DeliveryAttempt(order, false, at);
        attempt.reason = reason;
        attempt.comment = comment;
        return attempt;
    }
}
