package kz.tms.order;

import kz.tms.common.NotFoundException;
import kz.tms.common.Phones;
import kz.tms.common.RuleViolationException;
import kz.tms.user.CurrentUser;
import kz.tms.user.Role;
import kz.tms.user.User;
import kz.tms.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;

/**
 * Все изменения заявки. Каждое действие проверяет доступ к заявке, версию, с которой работал пользователь,
 * и разрешённость перехода, а затем пишет запись в историю.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class OrderService {

    public enum CodeResult { DELIVERED, WRONG, LOCKED }

    private static final SecureRandom RANDOM = new SecureRandom();

    private final OrderRepository orders;
    private final AttemptRepository attempts;
    private final StatusHistoryRepository history;
    private final UserRepository users;
    private final OrderClock clock;

    /** Заявка, если пользователь имеет право её видеть. Чужая неотличима от несуществующей. */
    @Transactional(readOnly = true)
    public DeliveryOrder get(CurrentUser actor, Long orderId) {
        DeliveryOrder order = orders.findWithUsersById(orderId).orElseThrow(NotFoundException::new);
        boolean visible = switch (actor.role()) {
            case CLIENT -> order.getClient().getId().equals(actor.id());
            case COURIER -> order.isAssignedTo(actor.id());
            case DISPATCHER -> true;
            case ADMIN -> false;
        };
        if (!visible) {
            throw new NotFoundException();
        }
        return order;
    }

    public DeliveryOrder create(CurrentUser client, OrderForm form) {
        if (!client.is(Role.CLIENT)) {
            throw new RuleViolationException("Заявку создаёт клиент.");
        }
        requireFutureSlot(form.getDeliveryDate(), form.getTimeSlot());

        DeliveryOrder order = new DeliveryOrder();
        order.setNumber("TMS-%06d".formatted(orders.nextNumber()));
        order.setClient(users.getReferenceById(client.id()));
        order.setRecipientName(form.getRecipientName().trim());
        order.setRecipientPhone(Phones.normalize(form.getRecipientPhone()));
        order.setAddress(form.getAddress().trim());
        order.setComment(trimToNull(form.getComment()));
        order.setCargo(form.getCargo().trim());
        order.setPlaces(form.getPlaces());
        order.setWeightKg(form.getWeightKg());
        order.setDeliveryDate(form.getDeliveryDate());
        order.setTimeSlot(form.getTimeSlot());
        order.setStatus(OrderStatus.NEW);
        order.setDeliveryCode("%04d".formatted(RANDOM.nextInt(10_000)));
        order.setTrackingKey(randomKey());
        order.setCreatedAt(clock.instant());
        orders.save(order);
        addHistory(order, null, client, "Заявка создана");
        return order;
    }

    public void cancel(CurrentUser actor, Long orderId, long version, String reason) {
        DeliveryOrder order = getForChange(actor, orderId, version);
        checkTransition(order, OrderStatus.CANCELLED, actor);
        changeStatus(order, OrderStatus.CANCELLED, actor, required(reason, "Укажите причину отмены."));
    }

    /** Назначает курьера на новую заявку или меняет его, пока отправление на складе. */
    public void assign(CurrentUser actor, Long orderId, long version, Long courierId) {
        DeliveryOrder order = getForChange(actor, orderId, version);
        boolean replacement = order.getStatus() == OrderStatus.ASSIGNED && actor.is(Role.DISPATCHER);
        // Повторная попытка требует новой даты, для неё есть reschedule
        if (!replacement && order.getStatus() != OrderStatus.NEW) {
            throw forbidden(order, OrderStatus.ASSIGNED);
        }
        if (!replacement) {
            checkTransition(order, OrderStatus.ASSIGNED, actor);
        }
        User courier = activeCourier(courierId);
        if (order.isAssignedTo(courierId)) {
            throw new RuleViolationException("Заявка уже назначена этому курьеру.");
        }
        String comment = replacement
                ? "Курьер изменён: " + order.getCourier().getName() + " → " + courier.getName()
                : "Курьер: " + courier.getName();
        order.setCourier(courier);
        changeStatus(order, OrderStatus.ASSIGNED, actor, comment);
    }

    public void unassign(CurrentUser actor, Long orderId, long version) {
        DeliveryOrder order = getForChange(actor, orderId, version);
        checkTransition(order, OrderStatus.NEW, actor);
        String comment = "Курьер снят: " + order.getCourier().getName();
        order.setCourier(null);
        changeStatus(order, OrderStatus.NEW, actor, comment);
    }

    public void reschedule(CurrentUser actor, Long orderId, long version, Long courierId, LocalDate date, TimeSlot slot) {
        DeliveryOrder order = getForChange(actor, orderId, version);
        if (order.getStatus() != OrderStatus.NOT_DELIVERED) {
            throw forbidden(order, OrderStatus.ASSIGNED);
        }
        checkTransition(order, OrderStatus.ASSIGNED, actor);
        if (!order.isAttemptsLeft()) {
            throw new RuleViolationException("Все три попытки использованы, доступен только возврат.");
        }
        if (date == null || slot == null) {
            throw new RuleViolationException("Укажите новую дату и интервал.");
        }
        requireFutureSlot(date, slot);
        User courier = activeCourier(courierId);
        order.setCourier(courier);
        order.setDeliveryDate(date);
        order.setTimeSlot(slot);
        changeStatus(order, OrderStatus.ASSIGNED, actor, "Попытка %d: %s, курьер %s"
                .formatted(order.getFailedAttempts() + 1, slot.getTitle(), courier.getName()));
    }

    public void returnToSender(CurrentUser actor, Long orderId, long version, String comment) {
        DeliveryOrder order = getForChange(actor, orderId, version);
        checkTransition(order, OrderStatus.RETURNED, actor);
        changeStatus(order, OrderStatus.RETURNED, actor, limited(comment));
    }

    public void pickUp(CurrentUser actor, Long orderId, long version) {
        DeliveryOrder order = getForChange(actor, orderId, version);
        checkTransition(order, OrderStatus.PICKED_UP, actor);
        changeStatus(order, OrderStatus.PICKED_UP, actor, null);
    }

    public void startDelivery(CurrentUser actor, Long orderId, long version) {
        DeliveryOrder order = getForChange(actor, orderId, version);
        checkTransition(order, OrderStatus.IN_TRANSIT, actor);
        changeStatus(order, OrderStatus.IN_TRANSIT, actor, null);
    }

    /** Неверный код возвращается результатом, а не исключением: иначе счётчик ошибок откатится. */
    public CodeResult deliverByCode(CurrentUser actor, Long orderId, long version, String code) {
        DeliveryOrder order = getForChange(actor, orderId, version);
        checkTransition(order, OrderStatus.DELIVERED, actor);
        if (order.isCodeLocked()) {
            return CodeResult.LOCKED;
        }
        if (code == null || !order.getDeliveryCode().equals(code.trim())) {
            order.setCodeErrors(order.getCodeErrors() + 1);
            return order.isCodeLocked() ? CodeResult.LOCKED : CodeResult.WRONG;
        }
        Instant now = clock.instant();
        attempts.save(DeliveryAttempt.byCode(order, now));
        order.setDeliveredAt(now);
        changeStatus(order, OrderStatus.DELIVERED, actor, "Вручено по коду");
        return CodeResult.DELIVERED;
    }

    public void deliverWithPhoto(CurrentUser actor, Long orderId, long version, String acceptedBy, byte[] photo) {
        DeliveryOrder order = getForChange(actor, orderId, version);
        checkTransition(order, OrderStatus.DELIVERED, actor);
        String receiver = required(acceptedBy, "Укажите, кому передано отправление.");
        if (receiver.length() > 150) {
            throw new RuleViolationException("Имя принявшего не должно быть длиннее 150 символов.");
        }
        Instant now = clock.instant();
        attempts.save(DeliveryAttempt.withPhoto(order, receiver, Photo.of(photo), now));
        order.setDeliveredAt(now);
        order.setDeliveredWithoutCode(true);
        changeStatus(order, OrderStatus.DELIVERED, actor, "Вручено без кода, принял: " + receiver);
    }

    public void fail(CurrentUser actor, Long orderId, long version, FailureReason reason, String comment) {
        DeliveryOrder order = getForChange(actor, orderId, version);
        checkTransition(order, OrderStatus.NOT_DELIVERED, actor);
        if (reason == null) {
            throw new RuleViolationException("Выберите причину невручения.");
        }
        String note = reason == FailureReason.OTHER
                ? required(comment, "Для причины «Другое» нужен комментарий.")
                : limited(comment);
        attempts.save(DeliveryAttempt.failed(order, reason, note, clock.instant()));
        order.setFailedAttempts(order.getFailedAttempts() + 1);
        changeStatus(order, OrderStatus.NOT_DELIVERED, actor, note == null ? reason.getTitle() : reason.getTitle() + ": " + note);
    }

    private DeliveryOrder getForChange(CurrentUser actor, Long orderId, long version) {
        DeliveryOrder order = get(actor, orderId);
        if (order.getVersion() != version) {
            throw new ObjectOptimisticLockingFailureException(DeliveryOrder.class, orderId);
        }
        return order;
    }

    private void checkTransition(DeliveryOrder order, OrderStatus target, CurrentUser actor) {
        if (!order.getStatus().canChangeTo(target, actor.role())) {
            throw forbidden(order, target);
        }
    }

    private RuleViolationException forbidden(DeliveryOrder order, OrderStatus target) {
        return new RuleViolationException("Переход «%s» → «%s» запрещён."
                .formatted(order.getStatus().getTitle(), target.getTitle()));
    }

    private void changeStatus(DeliveryOrder order, OrderStatus target, CurrentUser actor, String comment) {
        OrderStatus previous = order.getStatus();
        order.setStatus(target);
        addHistory(order, previous, actor, comment);
    }

    private void addHistory(DeliveryOrder order, OrderStatus previous, CurrentUser actor, String comment) {
        history.save(new StatusHistory(order, previous, order.getStatus(), users.getReferenceById(actor.id()),
                clock.instant(), comment));
    }

    private User activeCourier(Long courierId) {
        if (courierId == null) {
            throw new RuleViolationException("Выберите курьера.");
        }
        return users.findById(courierId)
                .filter(user -> user.getRole() == Role.COURIER && user.isActive())
                .orElseThrow(() -> new RuleViolationException("Курьер не найден или заблокирован."));
    }

    private void requireFutureSlot(LocalDate date, TimeSlot slot) {
        if (slot.endedBy(date, clock.now())) {
            throw new RuleViolationException("Выбранный интервал уже закончился.");
        }
    }

    private static String required(String text, String message) {
        String value = limited(text);
        if (value == null) {
            throw new RuleViolationException(message);
        }
        return value;
    }

    private static String limited(String text) {
        String value = trimToNull(text);
        if (value != null && value.length() > 500) {
            throw new RuleViolationException("Комментарий не должен быть длиннее 500 символов.");
        }
        return value;
    }

    private static String trimToNull(String text) {
        return StringUtils.hasText(text) ? text.trim() : null;
    }

    private static String randomKey() {
        byte[] bytes = new byte[18];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
