package kz.tms.order;

import kz.tms.common.NotFoundException;
import kz.tms.user.CurrentUser;
import kz.tms.user.Role;
import kz.tms.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

/** Карточка заявки: общая для клиента и диспетчера, набор действий зависит от роли. */
@Controller
@RequestMapping("/orders/{orderId}")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final OrderRepository orders;
    private final AttemptRepository attempts;
    private final StatusHistoryRepository history;
    private final UserRepository users;
    private final OrderClock clock;

    @GetMapping
    String card(@AuthenticationPrincipal CurrentUser me, @PathVariable Long orderId, Model model) {
        DeliveryOrder order = orderService.get(me, orderId);
        model.addAttribute("order", order);
        model.addAttribute("attempts", attempts.findViews(orderId));
        model.addAttribute("history", history.findByOrderIdOrderById(orderId));
        model.addAttribute("canCancel", order.getStatus().canChangeTo(OrderStatus.CANCELLED, me.role()));
        if (me.is(Role.CLIENT)) {
            // Код и ссылку передаёт получателю клиент, остальным ролям код не отдаётся
            model.addAttribute("deliveryCode", order.getDeliveryCode());
            model.addAttribute("trackingUrl", ServletUriComponentsBuilder.fromCurrentContextPath()
                    .path("/track/{key}").buildAndExpand(order.getTrackingKey()).toUriString());
        }
        if (me.is(Role.DISPATCHER)) {
            model.addAttribute("couriers", users.findByRoleAndActiveTrueOrderByName(Role.COURIER));
            model.addAttribute("load", new CourierLoad(
                    orders.countLoad(OrderStatus.COURIER_LOAD, List.of(order.getDeliveryDate()))));
            model.addAttribute("slots", TimeSlot.values());
            model.addAttribute("today", clock.today());
        }
        return "order/card";
    }

    @PostMapping("/cancel")
    String cancel(@AuthenticationPrincipal CurrentUser me, @PathVariable Long orderId, @RequestParam long version,
                  @RequestParam(required = false) String reason, RedirectAttributes redirect) {
        orderService.cancel(me, orderId, version, reason);
        redirect.addFlashAttribute("notice", "Заявка отменена");
        return "redirect:/orders/" + orderId;
    }

    @GetMapping("/attempts/{attemptNo}/photo")
    ResponseEntity<byte[]> photo(@AuthenticationPrincipal CurrentUser me, @PathVariable Long orderId,
                                 @PathVariable int attemptNo) {
        orderService.get(me, orderId);
        DeliveryAttempt attempt = attempts.findByOrderIdAndAttemptNo(orderId, attemptNo)
                .filter(found -> found.getPhoto() != null)
                .orElseThrow(NotFoundException::new);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(attempt.getPhotoType()))
                .cacheControl(CacheControl.noStore())
                .body(attempt.getPhoto());
    }
}
