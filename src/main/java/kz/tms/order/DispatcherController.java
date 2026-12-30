package kz.tms.order;

import kz.tms.user.CurrentUser;
import kz.tms.user.Role;
import kz.tms.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Controller
@RequestMapping("/dispatcher")
@RequiredArgsConstructor
public class DispatcherController {

    private static final int PAGE_SIZE = 50;

    private final OrderRepository orders;
    private final OrderService orderService;
    private final UserRepository users;
    private final OrderClock clock;

    @GetMapping
    String board(@ModelAttribute("filter") OrderFilter filter, @RequestParam(defaultValue = "0") int page, Model model) {
        LocalDateTime now = clock.now();
        LocalDate loadDate = filter.getDate() != null ? filter.getDate() : clock.today();
        Page<DeliveryOrder> found = orders.findAll(filter.toSpecification(now),
                PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Order.desc("deliveryDate"), Sort.Order.desc("id"))));

        Set<LocalDate> dates = new HashSet<>(found.map(DeliveryOrder::getDeliveryDate).getContent());
        dates.add(loadDate);

        model.addAttribute("orders", found);
        model.addAttribute("statuses", OrderStatus.values());
        model.addAttribute("slots", TimeSlot.values());
        model.addAttribute("allCouriers", users.findByRoleOrderByName(Role.COURIER));
        model.addAttribute("couriers", users.findByRoleAndActiveTrueOrderByName(Role.COURIER));
        model.addAttribute("load", new CourierLoad(orders.countLoad(OrderStatus.COURIER_LOAD, dates)));
        model.addAttribute("loadDate", loadDate);
        model.addAttribute("newCount", orders.count(OrderFilter.byStatus(OrderStatus.NEW).toSpecification(now)));
        model.addAttribute("failedCount", orders.count(OrderFilter.byStatus(OrderStatus.NOT_DELIVERED).toSpecification(now)));
        model.addAttribute("overdueCount", orders.count(OrderFilter.onlyOverdue().toSpecification(now)));
        return "dispatcher/board";
    }

    @PostMapping("/orders/{orderId}/assign")
    String assign(@AuthenticationPrincipal CurrentUser me, @PathVariable Long orderId, @RequestParam long version,
                  @RequestParam(required = false) Long courierId,
                  @RequestParam(defaultValue = "false") boolean fromBoard, RedirectAttributes redirect) {
        orderService.assign(me, orderId, version, courierId);
        redirect.addFlashAttribute("notice", "Курьер назначен");
        return fromBoard ? "redirect:/dispatcher" : "redirect:/orders/" + orderId;
    }

    @PostMapping("/orders/{orderId}/unassign")
    String unassign(@AuthenticationPrincipal CurrentUser me, @PathVariable Long orderId, @RequestParam long version,
                    RedirectAttributes redirect) {
        orderService.unassign(me, orderId, version);
        redirect.addFlashAttribute("notice", "Курьер снят, заявка снова новая");
        return "redirect:/orders/" + orderId;
    }

    @PostMapping("/orders/{orderId}/reschedule")
    String reschedule(@AuthenticationPrincipal CurrentUser me, @PathVariable Long orderId, @RequestParam long version,
                      @RequestParam(required = false) Long courierId,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                      @RequestParam(required = false) TimeSlot slot, RedirectAttributes redirect) {
        orderService.reschedule(me, orderId, version, courierId, date, slot);
        redirect.addFlashAttribute("notice", "Назначена новая попытка");
        return "redirect:/orders/" + orderId;
    }

    @PostMapping("/orders/{orderId}/return")
    String returnToSender(@AuthenticationPrincipal CurrentUser me, @PathVariable Long orderId,
                          @RequestParam long version, @RequestParam(required = false) String comment,
                          RedirectAttributes redirect) {
        orderService.returnToSender(me, orderId, version, comment);
        redirect.addFlashAttribute("notice", "Оформлен возврат");
        return "redirect:/orders/" + orderId;
    }
}
