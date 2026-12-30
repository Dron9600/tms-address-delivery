package kz.tms.order;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum FailureReason {
    ABSENT("Нет на месте"),
    NO_ANSWER("Не отвечает"),
    WRONG_ADDRESS("Неверный адрес"),
    REFUSED("Отказ"),
    OTHER("Другое");

    private final String title;
}
