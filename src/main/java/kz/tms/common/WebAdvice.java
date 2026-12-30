package kz.tms.common;

import jakarta.servlet.http.HttpServletRequest;
import kz.tms.user.CurrentUser;
import kz.tms.user.Role;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;

/** Общие данные страниц и понятные сообщения вместо ошибок. */
@ControllerAdvice
public class WebAdvice {

    static final String CONFLICT =
            "Заявку уже изменил другой пользователь. Ваше действие не выполнено, на экране актуальные данные.";

    @ModelAttribute("me")
    CurrentUser me(@AuthenticationPrincipal CurrentUser me) {
        return me;
    }

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    String notFound() {
        return "error/404";
    }

    @ExceptionHandler(RuleViolationException.class)
    String ruleViolation(RuleViolationException e, HttpServletRequest request,
                         @AuthenticationPrincipal CurrentUser me, RedirectAttributes redirect) {
        redirect.addFlashAttribute("problem", e.getMessage());
        return "redirect:" + backUrl(request, me);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    String conflict(HttpServletRequest request, @AuthenticationPrincipal CurrentUser me, RedirectAttributes redirect) {
        redirect.addFlashAttribute("problem", CONFLICT);
        return "redirect:" + backUrl(request, me);
    }

    /** Возвращает к заявке, с которой работал пользователь, или на его рабочий экран. */
    private String backUrl(HttpServletRequest request, CurrentUser me) {
        Object variables = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (variables instanceof Map<?, ?> map && map.get("orderId") != null) {
            return (me.is(Role.COURIER) ? "/courier/orders/" : "/orders/") + map.get("orderId");
        }
        return me.role().getHomeUrl();
    }
}
