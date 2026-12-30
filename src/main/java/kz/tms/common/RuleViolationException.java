package kz.tms.common;

/** Действие запрещено правилами. Текст показывается пользователю. */
public class RuleViolationException extends RuntimeException {

    public RuleViolationException(String message) {
        super(message);
    }
}
