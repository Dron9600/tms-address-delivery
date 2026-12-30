package kz.tms;

import kz.tms.order.DeliveryOrder;
import kz.tms.order.OrderRepository;
import kz.tms.order.OrderStatus;
import kz.tms.order.TimeSlot;
import kz.tms.user.CurrentUser;
import kz.tms.user.Role;
import kz.tms.user.User;
import kz.tms.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Общая основа: настоящая PostgreSQL, запросы проходят через HTTP-слой с проверкой прав. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IntegrationTest.ClockConfig.class)
public abstract class IntegrationTest {

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        TestClock testClock() {
            return new TestClock();
        }
    }

    protected static final LocalDate TODAY = LocalDate.of(2026, 3, 10);
    protected static final String PASSWORD = "password1";
    protected static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected OrderRepository orders;
    @Autowired
    protected UserRepository users;
    @Autowired
    protected TestClock clock;
    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    private PasswordEncoder passwordEncoder;

    protected CurrentUser client;
    protected CurrentUser otherClient;
    protected CurrentUser dispatcher;
    protected CurrentUser courier;
    protected CurrentUser otherCourier;
    protected CurrentUser admin;

    @BeforeEach
    void prepareData() {
        clock.set(TODAY.atTime(10, 0));
        jdbc.execute("truncate table status_history, delivery_attempt, delivery_order, app_user restart identity");
        client = createUser("client", Role.CLIENT);
        otherClient = createUser("client2", Role.CLIENT);
        dispatcher = createUser("dispatcher", Role.DISPATCHER);
        courier = createUser("courier", Role.COURIER);
        otherCourier = createUser("courier2", Role.COURIER);
        admin = createUser("admin", Role.ADMIN);
    }

    private CurrentUser createUser(String login, Role role) {
        return CurrentUser.of(users.save(new User("Имя " + login, login, passwordEncoder.encode(PASSWORD), null, role)));
    }

    protected ResultActions open(CurrentUser actor, String url) throws Exception {
        return mvc.perform(get(url).with(user(actor)));
    }

    /** Отправляет форму. Параметры идут парами: имя, значение. */
    protected ResultActions send(CurrentUser actor, String url, Object... params) throws Exception {
        return mvc.perform(withParams(post(url), params).with(user(actor)).with(csrf()));
    }

    /** Форма действия над заявкой с её текущей версией. */
    protected ResultActions act(CurrentUser actor, Long orderId, String url, Object... params) throws Exception {
        return mvc.perform(withParams(post(url, orderId), params)
                .param("version", String.valueOf(order(orderId).getVersion()))
                .with(user(actor)).with(csrf()));
    }

    protected ResultActions sendPhoto(CurrentUser actor, Long orderId, String acceptedBy, byte[] photo) throws Exception {
        return mvc.perform(multipart("/courier/orders/{id}/photo", orderId)
                .file("photo", photo)
                .param("acceptedBy", acceptedBy)
                .param("version", String.valueOf(order(orderId).getVersion()))
                .with(user(actor)).with(csrf()));
    }

    private static MockHttpServletRequestBuilder withParams(MockHttpServletRequestBuilder request, Object... params) {
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i].toString(), params[i + 1].toString());
        }
        return request;
    }

    protected DeliveryOrder order(Long id) {
        return orders.findWithUsersById(id).orElseThrow();
    }

    protected OrderStatus statusOf(Long id) {
        return order(id).getStatus();
    }

    protected String codeOf(Long id) {
        return order(id).getDeliveryCode();
    }

    protected String wrongCodeFor(Long id) {
        return codeOf(id).equals("0000") ? "1111" : "0000";
    }

    protected Long createOrder(CurrentUser owner, LocalDate date, TimeSlot slot) throws Exception {
        String location = send(owner, "/client/orders",
                "recipientName", "Айгуль", "recipientPhone", "8 (701) 123-45-67", "address", "пр. Абая, 10",
                "cargo", "Книги", "places", 2, "deliveryDate", date, "timeSlot", slot)
                .andReturn().getResponse().getRedirectedUrl();
        return Long.valueOf(location.substring("/orders/".length()));
    }

    /** Новая заявка на сегодня, доведённая до статуса «В пути». */
    protected Long orderInTransit() throws Exception {
        Long id = createOrder(client, TODAY, TimeSlot.AFTERNOON);
        act(dispatcher, id, "/dispatcher/orders/{id}/assign", "courierId", courier.id());
        goToRecipient(courier, id);
        return id;
    }

    protected void goToRecipient(CurrentUser actor, Long id) throws Exception {
        act(actor, id, "/courier/orders/{id}/pick-up");
        act(actor, id, "/courier/orders/{id}/start");
    }

    protected void fail(CurrentUser actor, Long id, String reason) throws Exception {
        act(actor, id, "/courier/orders/{id}/fail", "reason", reason);
    }

    protected void reschedule(CurrentUser courier, Long id, LocalDate date, TimeSlot slot) throws Exception {
        act(dispatcher, id, "/dispatcher/orders/{id}/reschedule", "courierId", courier.id(), "date", date, "slot", slot);
    }

    protected void at(LocalDateTime time) {
        clock.set(time);
    }
}
