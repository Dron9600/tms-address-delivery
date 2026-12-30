package kz.tms.order;

import kz.tms.user.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/courier")
@RequiredArgsConstructor
public class CourierController {

    private final OrderRepository orders;
    private final OrderService orderService;
    private final OrderClock clock;

    /** Заявки на сегодня и всё, что осталось незавершённым с прошлых дней. */
    @GetMapping
    String list(@AuthenticationPrincipal CurrentUser me, Model model) {
        List<DeliveryOrder> active = orders.findByCourierIdAndStatusInAndDeliveryDateLessThanEqual(
                        me.id(), OrderStatus.COURIER_LOAD, clock.today()).stream()
                .sorted(Comparator.comparing(DeliveryOrder::getDeliveryDate)
                        .thenComparing(DeliveryOrder::getTimeSlot)
                        .thenComparing(DeliveryOrder::getId))
                .toList();
        Map<String, List<DeliveryOrder>> groups = active.stream().collect(Collectors.groupingBy(
                order -> order.getDeliveryDate().isBefore(clock.today()) ? "Прошлые дни" : order.getTimeSlot().getTitle(),
                LinkedHashMap::new, Collectors.toList()));
        model.addAttribute("groups", groups);
        model.addAttribute("today", clock.today());
        return "courier/orders";
    }

    @GetMapping("/orders/{orderId}")
    String delivery(@AuthenticationPrincipal CurrentUser me, @PathVariable Long orderId, Model model) {
        model.addAttribute("order", orderService.get(me, orderId));
        model.addAttribute("reasons", FailureReason.values());
        return "courier/delivery";
    }

    @PostMapping("/orders/{orderId}/pick-up")
    String pickUp(@AuthenticationPrincipal CurrentUser me, @PathVariable Long orderId, @RequestParam long version,
                  RedirectAttributes redirect) {
        orderService.pickUp(me, orderId, version);
        redirect.addFlashAttribute("notice", "Отправление забрано");
        return "redirect:/courier";
    }

    @PostMapping("/orders/{orderId}/start")
    String start(@AuthenticationPrincipal CurrentUser me, @PathVariable Long orderId, @RequestParam long version) {
        orderService.startDelivery(me, orderId, version);
        return "redirect:/courier/orders/" + orderId;
    }

    @PostMapping("/orders/{orderId}/code")
    String deliverByCode(@AuthenticationPrincipal CurrentUser me, @PathVariable Long orderId,
                         @RequestParam long version, @RequestParam(required = false) String code,
                         RedirectAttributes redirect) {
        return switch (orderService.deliverByCode(me, orderId, version, code)) {
            case DELIVERED -> {
                redirect.addFlashAttribute("notice", "Отправление вручено");
                yield "redirect:/courier";
            }
            case WRONG -> {
                redirect.addFlashAttribute("problem", "Неверный код, заявка не закрыта.");
                yield "redirect:/courier/orders/" + orderId;
            }
            case LOCKED -> {
                redirect.addFlashAttribute("problem", "Ввод кода заблокирован. Подтвердите вручение фото.");
                yield "redirect:/courier/orders/" + orderId;
            }
        };
    }

    @PostMapping("/orders/{orderId}/photo")
    String deliverWithPhoto(@AuthenticationPrincipal CurrentUser me, @PathVariable Long orderId,
                            @RequestParam long version, @RequestParam(required = false) String acceptedBy,
                            @RequestParam MultipartFile photo, RedirectAttributes redirect) throws IOException {
        orderService.deliverWithPhoto(me, orderId, version, acceptedBy, photo.getBytes());
        redirect.addFlashAttribute("notice", "Отправление вручено без кода");
        return "redirect:/courier";
    }

    @PostMapping("/orders/{orderId}/fail")
    String fail(@AuthenticationPrincipal CurrentUser me, @PathVariable Long orderId, @RequestParam long version,
                @RequestParam(required = false) FailureReason reason, @RequestParam(required = false) String comment,
                RedirectAttributes redirect) {
        orderService.fail(me, orderId, version, reason, comment);
        redirect.addFlashAttribute("notice", "Невручение записано. Верните отправление на склад сегодня.");
        return "redirect:/courier";
    }
}
