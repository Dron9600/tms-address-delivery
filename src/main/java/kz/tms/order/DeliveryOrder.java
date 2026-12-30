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
import jakarta.persistence.Version;
import kz.tms.user.User;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
public class DeliveryOrder {

    public static final int MAX_ATTEMPTS = 3;
    public static final int MAX_CODE_ERRORS = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    private String number;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id")
    private User client;

    private String recipientName;
    private String recipientPhone;
    private String address;
    private String comment;
    private String cargo;
    private int places;
    private BigDecimal weightKg;
    private LocalDate deliveryDate;

    @Enumerated(EnumType.STRING)
    private TimeSlot timeSlot;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "courier_id")
    private User courier;

    private String deliveryCode;
    private int codeErrors;
    private String trackingKey;
    private int failedAttempts;
    private Instant deliveredAt;
    private boolean deliveredWithoutCode;
    private Instant createdAt;

    @Version
    @Setter(AccessLevel.NONE)
    private long version;

    public boolean isOverdueAt(LocalDateTime moment) {
        return !status.isFinished() && timeSlot.endedBy(deliveryDate, moment);
    }

    public boolean isCodeLocked() {
        return codeErrors >= MAX_CODE_ERRORS;
    }

    public boolean isAttemptsLeft() {
        return failedAttempts < MAX_ATTEMPTS;
    }

    public boolean isAssignedTo(Long userId) {
        return courier != null && courier.getId().equals(userId);
    }
}
