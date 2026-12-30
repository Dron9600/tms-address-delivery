package kz.tms.report;

import kz.tms.IntegrationTest;
import kz.tms.order.FailureReason;
import kz.tms.order.TimeSlot;
import kz.tms.user.CurrentUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ReportTest extends IntegrationTest {

    @Autowired
    private ReportService reportService;

    @Test
    @DisplayName("Цифры отчёта совпадают с ручным подсчётом")
    void numbers() throws Exception {
        // Курьер 1: ровно в конец интервала (вовремя) и на минуту позже (с опозданием), обе с первой попытки
        deliver(courier, TODAY, TimeSlot.AFTERNOON, TODAY.atTime(18, 0));
        deliver(courier, TODAY, TimeSlot.AFTERNOON, TODAY.atTime(18, 1));

        // Курьер 1 не застал получателя, курьер 2 вручил вовремя на следующий день
        at(TODAY.atTime(10, 0));
        Long id = assigned(courier, TODAY, TimeSlot.EVENING);
        goToRecipient(courier, id);
        at(TODAY.atTime(23, 59));
        fail(courier, id, "NO_ANSWER");
        reschedule(otherCourier, id, TODAY.plusDays(1), TimeSlot.MORNING);
        goToRecipient(otherCourier, id);
        at(TODAY.plusDays(1).atTime(9, 30));
        act(otherCourier, id, "/courier/orders/{id}/code", "code", codeOf(id));

        Report both = reportService.build(TODAY, TODAY.plusDays(1));
        assertThat(both.total()).isEqualTo(new Report.Totals(3, 2, 2, 1));
        assertThat(both.couriers()).containsExactly(
                new Report.CourierLine("Имя courier", new Report.Totals(2, 1, 2, 1)),
                new Report.CourierLine("Имя courier2", new Report.Totals(1, 1, 0, 0)));
        assertThat(both.reasons()).containsEntry(FailureReason.NO_ANSWER, 1L).containsEntry(FailureReason.ABSENT, 0L);

        // Попытка в 23:59 остаётся в своём дне по времени города
        assertThat(reportService.build(TODAY, TODAY).total()).isEqualTo(new Report.Totals(2, 1, 2, 1));
        assertThat(reportService.build(TODAY.plusDays(1), TODAY.plusDays(1)).total()).isEqualTo(new Report.Totals(1, 1, 0, 0));

        String period = "?from=" + TODAY + "&to=" + TODAY.plusDays(1);
        open(dispatcher, "/report" + period).andExpect(status().isOk()).andExpect(content().string(containsString("67%")));
        open(admin, "/report/csv" + period)
                .andExpect(content().string(startsWith("\uFEFFПериод;2026-03-10;2026-03-11")))
                .andExpect(content().string(containsString("Итого;3;2;2;1")))
                .andExpect(content().string(containsString("Не отвечает;1")));
    }

    @Test
    @DisplayName("Пустой период показывается без деления на ноль")
    void emptyPeriod() throws Exception {
        open(dispatcher, "/report").andExpect(status().isOk()).andExpect(content().string(containsString("—")));
    }

    private void deliver(CurrentUser actor, LocalDate date, TimeSlot slot, LocalDateTime deliveredAt) throws Exception {
        at(date.atTime(10, 0));
        Long id = assigned(actor, date, slot);
        goToRecipient(actor, id);
        at(deliveredAt);
        act(actor, id, "/courier/orders/{id}/code", "code", codeOf(id));
    }

    private Long assigned(CurrentUser actor, LocalDate date, TimeSlot slot) throws Exception {
        Long id = createOrder(client, date, slot);
        act(dispatcher, id, "/dispatcher/orders/{id}/assign", "courierId", actor.id());
        return id;
    }
}
