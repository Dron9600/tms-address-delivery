package kz.tms.order;

import jakarta.validation.Valid;
import kz.tms.user.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/client/orders")
@RequiredArgsConstructor
public class ClientController {

    private static final int PAGE_SIZE = 20;

    private final OrderRepository orders;
    private final OrderService orderService;
    private final OrderClock clock;

    @GetMapping
    String list(@AuthenticationPrincipal CurrentUser me, @RequestParam(defaultValue = "") String q,
                @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("orders", orders.findByClientIdAndNumberContainingIgnoreCase(me.id(), q.trim(),
                PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id"))));
        model.addAttribute("q", q);
        return "client/orders";
    }

    @GetMapping("/new")
    String form(@ModelAttribute("form") OrderForm form, Model model) {
        return formPage(model);
    }

    @PostMapping
    String create(@AuthenticationPrincipal CurrentUser me, @Valid @ModelAttribute("form") OrderForm form,
                  BindingResult errors, Model model, RedirectAttributes redirect) {
        if (form.getDeliveryDate() != null) {
            if (form.getDeliveryDate().isBefore(clock.today())) {
                errors.rejectValue("deliveryDate", "past", "Дата уже прошла");
            } else if (form.getTimeSlot() != null && form.getTimeSlot().endedBy(form.getDeliveryDate(), clock.now())) {
                errors.rejectValue("timeSlot", "past", "Этот интервал сегодня уже закончился");
            }
        }
        if (errors.hasErrors()) {
            return formPage(model);
        }
        DeliveryOrder order = orderService.create(me, form);
        redirect.addFlashAttribute("notice",
                "Заявка " + order.getNumber() + " создана. Передайте получателю код вручения и ссылку.");
        return "redirect:/orders/" + order.getId();
    }

    private String formPage(Model model) {
        model.addAttribute("slots", TimeSlot.values());
        model.addAttribute("today", clock.today());
        return "client/order-form";
    }
}
