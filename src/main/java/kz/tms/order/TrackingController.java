package kz.tms.order;

import kz.tms.common.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.time.LocalDate;

@Controller
@RequiredArgsConstructor
public class TrackingController {

    /** Всё, что видит получатель. Адрес, телефон и код в шаблон не передаются вовсе. */
    public record Tracking(String number, OrderStatus status, LocalDate date, TimeSlot slot) {
    }

    private final OrderRepository orders;

    @GetMapping("/track/{key}")
    String track(@PathVariable String key, Model model) {
        DeliveryOrder order = orders.findByTrackingKey(key).orElseThrow(NotFoundException::new);
        model.addAttribute("tracking", new Tracking(order.getNumber(), order.getStatus(),
                order.getDeliveryDate(), order.getTimeSlot()));
        return "track";
    }
}
