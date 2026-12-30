package kz.tms.order;

import kz.tms.user.Role;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static java.util.Map.entry;
import static kz.tms.user.Role.CLIENT;
import static kz.tms.user.Role.COURIER;
import static kz.tms.user.Role.DISPATCHER;

@Getter
@RequiredArgsConstructor
public enum OrderStatus {
    NEW("Новая"),
    ASSIGNED("Назначена"),
    PICKED_UP("Забрана"),
    IN_TRANSIT("В пути"),
    DELIVERED("Вручена"),
    NOT_DELIVERED("Не вручена"),
    RETURNED("Возврат"),
    CANCELLED("Отменена");

    /** Отправление на руках у курьера. */
    public static final Set<OrderStatus> WITH_COURIER = EnumSet.of(PICKED_UP, IN_TRANSIT);
    /** Составляют загрузку курьера. */
    public static final Set<OrderStatus> COURIER_LOAD = EnumSet.of(ASSIGNED, PICKED_UP, IN_TRANSIT);
    public static final Set<OrderStatus> FINISHED = EnumSet.of(DELIVERED, RETURNED, CANCELLED);
    public static final Set<OrderStatus> UNFINISHED = EnumSet.complementOf(EnumSet.of(DELIVERED, RETURNED, CANCELLED));

    /** Единственное место, где описаны разрешённые переходы и кто их выполняет. */
    private static final Map<OrderStatus, Map<OrderStatus, Set<Role>>> TRANSITIONS = Map.of(
            NEW, Map.of(
                    ASSIGNED, Set.of(DISPATCHER),
                    CANCELLED, Set.of(CLIENT, DISPATCHER)),
            ASSIGNED, Map.ofEntries(
                    entry(NEW, Set.of(DISPATCHER)),
                    entry(CANCELLED, Set.of(DISPATCHER)),
                    entry(PICKED_UP, Set.of(COURIER))),
            PICKED_UP, Map.of(
                    IN_TRANSIT, Set.of(COURIER)),
            IN_TRANSIT, Map.of(
                    DELIVERED, Set.of(COURIER),
                    NOT_DELIVERED, Set.of(COURIER)),
            NOT_DELIVERED, Map.of(
                    ASSIGNED, Set.of(DISPATCHER),
                    RETURNED, Set.of(DISPATCHER)));

    private final String title;

    public boolean canChangeTo(OrderStatus target, Role role) {
        return TRANSITIONS.getOrDefault(this, Map.of()).getOrDefault(target, Set.of()).contains(role);
    }

    public boolean isFinished() {
        return FINISHED.contains(this);
    }
}
