package kz.tms;

import kz.tms.order.OrderStatus;
import kz.tms.order.TimeSlot;
import kz.tms.user.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AccessTest extends IntegrationTest {

    @Test
    @DisplayName("Вход ведёт на рабочий экран своей роли")
    void loginByRole() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(formLogin().user("COURIER").password(PASSWORD)).andExpect(redirectedUrl("/"));
        open(client, "/").andExpect(redirectedUrl("/client/orders"));
        open(dispatcher, "/").andExpect(redirectedUrl("/dispatcher"));
        open(courier, "/").andExpect(redirectedUrl("/courier"));
        open(admin, "/").andExpect(redirectedUrl("/admin/users"));
        mvc.perform(formLogin().user("courier").password("wrong")).andExpect(redirectedUrl("/login?error"));
        mvc.perform(get("/dispatcher")).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @DisplayName("Пароль хранится только в виде хеша")
    void passwordIsHashed() {
        assertThat(users.findByLoginIgnoreCase("client").orElseThrow().getPasswordHash())
                .startsWith("$2").doesNotContain(PASSWORD);
    }

    @Test
    @DisplayName("Чужие заявки не открываются и не меняются")
    void foreignOrders() throws Exception {
        Long id = orderInTransit();
        open(otherClient, "/orders/" + id).andExpect(status().isNotFound());
        open(otherClient, "/client/orders").andExpect(content().string(not(containsString(order(id).getNumber()))));
        open(otherCourier, "/courier/orders/" + id).andExpect(status().isNotFound());
        open(otherCourier, "/courier").andExpect(content().string(not(containsString(order(id).getNumber()))));
        act(otherCourier, id, "/courier/orders/{id}/code", "code", codeOf(id)).andExpect(status().isNotFound());
        assertThat(statusOf(id)).isEqualTo(OrderStatus.IN_TRANSIT);
    }

    @Test
    @DisplayName("Экраны других ролей закрыты")
    void foreignScreens() throws Exception {
        open(client, "/dispatcher").andExpect(status().isForbidden());
        open(client, "/report").andExpect(status().isForbidden());
        open(courier, "/admin/users").andExpect(status().isForbidden());
        open(courier, "/client/orders").andExpect(status().isForbidden());
        open(dispatcher, "/admin/users").andExpect(status().isForbidden());
        open(admin, "/dispatcher").andExpect(status().isForbidden());
        open(admin, "/report").andExpect(status().isOk());
    }

    @Test
    @DisplayName("Код вручения виден только клиенту")
    void deliveryCodeIsPrivate() throws Exception {
        Long id = createOrder(client, TODAY, TimeSlot.AFTERNOON);
        String block = "Код вручения";
        open(client, "/orders/" + id).andExpect(content().string(containsString(block)))
                .andExpect(content().string(containsString(codeOf(id))));
        open(dispatcher, "/orders/" + id).andExpect(content().string(not(containsString(block))));
    }

    @Test
    @DisplayName("Получатель без входа видит номер, статус, дату и интервал, но не адрес, телефон и код")
    void trackingPage() throws Exception {
        Long id = createOrder(client, TODAY, TimeSlot.AFTERNOON);
        String key = order(id).getTrackingKey();
        assertThat(key).hasSize(24).doesNotContain(order(id).getNumber());
        mvc.perform(get("/track/" + key)).andExpect(status().isOk())
                .andExpect(content().string(containsString(order(id).getNumber())))
                .andExpect(content().string(containsString("13:00–18:00")))
                .andExpect(content().string(not(containsString("Абая"))))
                .andExpect(content().string(not(containsString("+7701"))))
                .andExpect(content().string(not(containsString("Айгуль"))));
        mvc.perform(get("/track/" + order(id).getNumber())).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Администратор создаёт пользователя, меняет роль и блокирует; открытая сессия сразу закрывается")
    void userManagement() throws Exception {
        open(admin, "/admin/users").andExpect(status().isOk());
        send(admin, "/admin/users", "name", "Новый", "login", "Client", "password", "password1", "role", "COURIER")
                .andExpect(content().string(containsString("Логин уже занят")));
        send(admin, "/admin/users", "name", "Новый", "login", "newbie", "password", "password1", "role", "CLIENT")
                .andExpect(redirectedUrl("/admin/users"));
        Long id = users.findByLoginIgnoreCase("newbie").orElseThrow().getId();
        send(admin, "/admin/users/" + id + "/role", "role", "COURIER");
        assertThat(users.findById(id).orElseThrow().getRole()).isEqualTo(Role.COURIER);

        MockHttpSession session = (MockHttpSession) mvc.perform(formLogin().user("newbie").password("password1"))
                .andReturn().getRequest().getSession();
        mvc.perform(get("/courier").session(session)).andExpect(status().isOk());
        send(admin, "/admin/users/" + id + "/active", "active", false);
        mvc.perform(get("/courier").session(session)).andExpect(redirectedUrl("/login?blocked"));
        mvc.perform(formLogin().user("newbie").password("password1")).andExpect(redirectedUrl("/login?error"));
    }

    @Test
    @DisplayName("Нельзя заблокировать себя и курьера с отправлением на руках")
    void blockingRules() throws Exception {
        orderInTransit();
        send(admin, "/admin/users/" + courier.id() + "/active", "active", false)
                .andExpect(flash().attribute("problem", containsString("на руках")));
        send(admin, "/admin/users/" + admin.id() + "/active", "active", false);
        assertThat(users.findById(courier.id()).orElseThrow().isActive()).isTrue();
        assertThat(users.findById(admin.id()).orElseThrow().isActive()).isTrue();
    }

    @Test
    @DisplayName("Заблокированный курьер не назначается")
    void blockedCourierIsNotAssigned() throws Exception {
        Long id = createOrder(client, TODAY, TimeSlot.EVENING);
        send(admin, "/admin/users/" + courier.id() + "/active", "active", false);
        act(dispatcher, id, "/dispatcher/orders/{id}/assign", "courierId", courier.id());
        assertThat(statusOf(id)).isEqualTo(OrderStatus.NEW);
    }
}
