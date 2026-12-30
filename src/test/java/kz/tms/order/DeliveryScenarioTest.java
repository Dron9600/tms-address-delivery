package kz.tms.order;

import kz.tms.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Критерии приёмки, которые относятся к пути заявки. */
class DeliveryScenarioTest extends IntegrationTest {

    @Autowired
    private StatusHistoryRepository history;
    @Autowired
    private AttemptRepository attempts;

    @Test
    @DisplayName("Заявка проходит от создания до вручения по коду под тремя ролями")
    void fullPath() throws Exception {
        Long id = createOrder(client, TODAY, TimeSlot.AFTERNOON);
        assertThat(order(id).getRecipientPhone()).isEqualTo("+77011234567");
        assertThat(codeOf(id)).matches("\\d{4}");
        open(client, "/client/orders").andExpect(content().string(containsString(order(id).getNumber())));
        open(client, "/client/orders/new").andExpect(status().isOk());

        open(dispatcher, "/dispatcher").andExpect(content().string(containsString("Имя courier (0)")));
        act(dispatcher, id, "/dispatcher/orders/{id}/assign", "courierId", courier.id());
        assertThat(statusOf(id)).isEqualTo(OrderStatus.ASSIGNED);

        open(courier, "/courier").andExpect(content().string(containsString("Забрана")));
        act(courier, id, "/courier/orders/{id}/pick-up");
        assertThat(statusOf(id)).isEqualTo(OrderStatus.PICKED_UP);
        act(courier, id, "/courier/orders/{id}/start");
        assertThat(statusOf(id)).isEqualTo(OrderStatus.IN_TRANSIT);
        open(courier, "/courier/orders/" + id).andExpect(content().string(containsString("Вручить по коду")));

        at(TODAY.atTime(14, 25));
        act(courier, id, "/courier/orders/{id}/code", "code", codeOf(id)).andExpect(redirectedUrl("/courier"));

        assertThat(statusOf(id)).isEqualTo(OrderStatus.DELIVERED);
        open(client, "/orders/" + id).andExpect(content().string(containsString("10.03.2026 14:25")));
        assertThat(history.findByOrderIdOrderById(id)).extracting(StatusHistory::getToStatus).containsExactly(
                OrderStatus.NEW, OrderStatus.ASSIGNED, OrderStatus.PICKED_UP, OrderStatus.IN_TRANSIT, OrderStatus.DELIVERED);
    }

    @Test
    @DisplayName("Невручённая заявка получает новую дату и вручается со второй попытки другим курьером")
    void secondAttempt() throws Exception {
        Long id = orderInTransit();
        fail(courier, id, "ABSENT");
        assertThat(statusOf(id)).isEqualTo(OrderStatus.NOT_DELIVERED);
        open(dispatcher, "/orders/" + id).andExpect(content().string(containsString("Попытка 2 из 3")));

        reschedule(otherCourier, id, TODAY.plusDays(1), TimeSlot.MORNING);
        assertThat(order(id).getDeliveryDate()).isEqualTo(TODAY.plusDays(1));

        at(TODAY.plusDays(1).atTime(11, 0));
        goToRecipient(otherCourier, id);
        act(otherCourier, id, "/courier/orders/{id}/code", "code", codeOf(id));

        assertThat(statusOf(id)).isEqualTo(OrderStatus.DELIVERED);
        assertThat(attempts.findViews(id)).extracting(AttemptView::attemptNo).containsExactly(1, 2);
        // План первой попытки сохранился, хотя дата заявки изменилась
        assertThat(attempts.findViews(id).getFirst().plannedDate()).isEqualTo(TODAY);
    }

    @Test
    @DisplayName("После третьей неудачной попытки доступен только возврат")
    void onlyReturnAfterThirdFailure() throws Exception {
        Long id = orderInTransit();
        fail(courier, id, "ABSENT");
        for (int day = 1; day <= 2; day++) {
            reschedule(courier, id, TODAY.plusDays(day), TimeSlot.EVENING);
            goToRecipient(courier, id);
            fail(courier, id, "NO_ANSWER");
        }
        assertThat(order(id).getFailedAttempts()).isEqualTo(3);

        open(dispatcher, "/orders/" + id).andExpect(content().string(not(containsString("Назначить повторно"))));
        reschedule(courier, id, TODAY.plusDays(3), TimeSlot.EVENING);
        assertThat(statusOf(id)).isEqualTo(OrderStatus.NOT_DELIVERED);

        act(dispatcher, id, "/dispatcher/orders/{id}/return");
        assertThat(statusOf(id)).isEqualTo(OrderStatus.RETURNED);
    }

    @Test
    @DisplayName("Неверный код не закрывает заявку, после пяти ошибок остаётся только фото")
    void wrongCode() throws Exception {
        Long id = orderInTransit();
        act(courier, id, "/courier/orders/{id}/code", "code", wrongCodeFor(id))
                .andExpect(flash().attribute("problem", containsString("Неверный код")));
        assertThat(statusOf(id)).isEqualTo(OrderStatus.IN_TRANSIT);

        for (int i = 2; i <= 5; i++) {
            act(courier, id, "/courier/orders/{id}/code", "code", wrongCodeFor(id));
        }
        assertThat(order(id).isCodeLocked()).isTrue();
        act(courier, id, "/courier/orders/{id}/code", "code", codeOf(id));
        assertThat(statusOf(id)).isEqualTo(OrderStatus.IN_TRANSIT);
        open(courier, "/courier/orders/" + id).andExpect(content().string(not(containsString("Вручить по коду"))));

        sendPhoto(courier, id, "Охранник Сергей", JPEG);
        assertThat(statusOf(id)).isEqualTo(OrderStatus.DELIVERED);
    }

    @Test
    @DisplayName("Вручение без кода требует фото и имя, отмечается в заявке и отбирается фильтром")
    void deliveryWithPhoto() throws Exception {
        Long id = orderInTransit();
        sendPhoto(courier, id, " ", JPEG);
        assertThat(statusOf(id)).isEqualTo(OrderStatus.IN_TRANSIT);
        sendPhoto(courier, id, "Сосед", "<html>".getBytes());
        assertThat(statusOf(id)).isEqualTo(OrderStatus.IN_TRANSIT);

        sendPhoto(courier, id, "Сосед", JPEG);
        assertThat(statusOf(id)).isEqualTo(OrderStatus.DELIVERED);
        assertThat(order(id).isDeliveredWithoutCode()).isTrue();

        Long byCode = orderInTransit();
        act(courier, byCode, "/courier/orders/{id}/code", "code", codeOf(byCode));
        open(dispatcher, "/dispatcher?withoutCode=true")
                .andExpect(content().string(containsString(order(id).getNumber())))
                .andExpect(content().string(not(containsString(order(byCode).getNumber()))));

        String photoUrl = "/orders/" + id + "/attempts/1/photo";
        open(client, photoUrl).andExpect(content().contentType("image/jpeg")).andExpect(content().bytes(JPEG));
        open(otherClient, photoUrl).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Причина «Другое» требует комментария")
    void otherReasonNeedsComment() throws Exception {
        Long id = orderInTransit();
        fail(courier, id, "OTHER");
        assertThat(statusOf(id)).isEqualTo(OrderStatus.IN_TRANSIT);
        act(courier, id, "/courier/orders/{id}/fail", "reason", "OTHER", "comment", "Сломан лифт");
        assertThat(statusOf(id)).isEqualTo(OrderStatus.NOT_DELIVERED);
    }

    @Test
    @DisplayName("Запрещённый переход отклоняется сервером")
    void forbiddenTransitions() throws Exception {
        Long id = createOrder(client, TODAY, TimeSlot.EVENING);
        act(dispatcher, id, "/dispatcher/orders/{id}/return")
                .andExpect(flash().attribute("problem", containsString("запрещён")));
        assertThat(statusOf(id)).isEqualTo(OrderStatus.NEW);

        act(dispatcher, id, "/dispatcher/orders/{id}/assign", "courierId", courier.id());
        act(courier, id, "/courier/orders/{id}/code", "code", codeOf(id));
        assertThat(statusOf(id)).isEqualTo(OrderStatus.ASSIGNED);

        // Клиент отменяет только до назначения, диспетчер до выдачи со склада
        act(client, id, "/orders/{id}/cancel", "reason", "Передумал");
        assertThat(statusOf(id)).isEqualTo(OrderStatus.ASSIGNED);
        act(courier, id, "/courier/orders/{id}/pick-up");
        act(dispatcher, id, "/orders/{id}/cancel", "reason", "Нет товара");
        assertThat(statusOf(id)).isEqualTo(OrderStatus.PICKED_UP);
    }

    @Test
    @DisplayName("Отмена требует причину")
    void cancelNeedsReason() throws Exception {
        Long id = createOrder(client, TODAY, TimeSlot.EVENING);
        act(client, id, "/orders/{id}/cancel", "reason", " ");
        assertThat(statusOf(id)).isEqualTo(OrderStatus.NEW);
        act(client, id, "/orders/{id}/cancel", "reason", "Передумал");
        assertThat(statusOf(id)).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    @DisplayName("Диспетчер меняет и снимает курьера, пока отправление на складе")
    void changeCourier() throws Exception {
        Long id = createOrder(client, TODAY, TimeSlot.EVENING);
        act(dispatcher, id, "/dispatcher/orders/{id}/assign", "courierId", courier.id());
        act(dispatcher, id, "/dispatcher/orders/{id}/assign", "courierId", otherCourier.id());
        assertThat(order(id).isAssignedTo(otherCourier.id())).isTrue();
        act(dispatcher, id, "/dispatcher/orders/{id}/unassign");
        assertThat(statusOf(id)).isEqualTo(OrderStatus.NEW);
        assertThat(order(id).getCourier()).isNull();
    }

    @Test
    @DisplayName("Правка по устаревшей странице не затирает чужую и сообщает об этом")
    void concurrentChange() throws Exception {
        Long id = createOrder(client, TODAY, TimeSlot.EVENING);
        long seenByBoth = order(id).getVersion();
        send(dispatcher, "/dispatcher/orders/" + id + "/assign", "version", seenByBoth, "courierId", courier.id());
        send(client, "/orders/" + id + "/cancel", "version", seenByBoth, "reason", "Передумал")
                .andExpect(redirectedUrl("/orders/" + id))
                .andExpect(flash().attribute("problem", containsString("уже изменил другой пользователь")));
        assertThat(statusOf(id)).isEqualTo(OrderStatus.ASSIGNED);
    }

    @Test
    @DisplayName("Форма отклоняет неверный телефон, прошедшую дату и закончившийся интервал")
    void formValidation() throws Exception {
        send(client, "/client/orders", "recipientName", "Айгуль", "recipientPhone", "12345", "address", "пр. Абая, 10",
                "cargo", "Книги", "places", 1, "deliveryDate", TODAY.minusDays(1), "timeSlot", "MORNING")
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Телефон в формате")))
                .andExpect(content().string(containsString("Дата уже прошла")));
        at(TODAY.atTime(13, 1));
        send(client, "/client/orders", "recipientName", "Айгуль", "recipientPhone", "+77011234567", "address", "пр. Абая, 10",
                "cargo", "Книги", "places", 1, "deliveryDate", TODAY, "timeSlot", "MORNING")
                .andExpect(content().string(containsString("уже закончился")));
        assertThat(orders.count()).isZero();
    }

    @Test
    @DisplayName("Просроченная заявка попадает в фильтр сразу после конца интервала")
    void overdueFilter() throws Exception {
        Long id = createOrder(client, TODAY, TimeSlot.MORNING);
        String number = order(id).getNumber();
        at(TODAY.atTime(13, 0));
        open(dispatcher, "/dispatcher?overdue=true").andExpect(content().string(not(containsString(number))));
        at(TODAY.atTime(13, 1));
        open(dispatcher, "/dispatcher?overdue=true&date=&status=&courierId=")
                .andExpect(content().string(containsString(number)));
        act(client, id, "/orders/{id}/cancel", "reason", "Передумал");
        open(dispatcher, "/dispatcher?overdue=true").andExpect(content().string(not(containsString(number))));
    }
}
