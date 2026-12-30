package kz.tms.order;

import kz.tms.user.Role;
import kz.tms.user.User;
import kz.tms.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;

/**
 * Тестовые данные профиля demo. Даты считаются от сегодняшнего дня, ожидаемые цифры отчёта записаны в README
 * и проверяются тестом DemoDataTest.
 */
@Slf4j
@Component
@Profile("demo")
@RequiredArgsConstructor
public class DemoDataLoader implements ApplicationRunner {

    private static final String PASSWORD = "demo12345";

    private final UserRepository users;
    private final OrderRepository orders;
    private final AttemptRepository attempts;
    private final StatusHistoryRepository history;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        user("Админ Системы", "admin", Role.ADMIN);
        User dispatcher = user("Дина Диспетчер", "dispatcher", Role.DISPATCHER);
        User client = user("Магазин «Алма»", "client", Role.CLIENT);
        User client2 = user("Аптека «Шипа»", "client2", Role.CLIENT);
        User ivan = user("Иван Курьер", "courier", Role.COURIER);
        User askar = user("Аскар Курьер", "courier2", Role.COURIER);

        LocalDate today = LocalDate.now(clock);
        Instant now = clock.instant();

        // Вручена вовремя с первой попытки
        DeliveryOrder order = order(client, "Айгуль Серикова", "пр. Абая, 10, кв. 5", "Книги", day(1), TimeSlot.MORNING, "1001");
        toTransit(order, dispatcher, ivan, at(1, 9, 10));
        deliver(order, ivan, at(1, 11, 20));

        // Вручена с первой попытки, но после окончания интервала
        order = order(client, "Пётр Ли", "ул. Сатпаева, 22", "Кофеварка", day(1), TimeSlot.AFTERNOON, "1002");
        toTransit(order, dispatcher, ivan, at(1, 13, 5));
        deliver(order, ivan, at(1, 18, 40));

        // Вручена вовремя со второй попытки
        order = order(client2, "Марат Ибраев", "мкр. Самал-2, 33, кв. 12", "Лекарства", day(3), TimeSlot.EVENING, "1003");
        toTransit(order, dispatcher, askar, at(3, 18, 5));
        fail(order, askar, FailureReason.NO_ANSWER, at(3, 20, 30));
        retry(order, dispatcher, askar, day(2), TimeSlot.MORNING, at(2, 8, 30));
        toTransit(order, dispatcher, askar, at(2, 9, 15));
        deliver(order, askar, at(2, 12, 0));

        // Вручена вовремя без кода, с фото
        order = order(client2, "Ольга Ким", "ул. Толе би, 101", "Тонометр", day(2), TimeSlot.EVENING, "1004");
        toTransit(order, dispatcher, askar, at(2, 18, 10));
        deliverWithPhoto(order, askar, "Охранник Сергей", at(2, 20, 10));

        // Три неудачные попытки и возврат
        order = order(client, "Данияр Омаров", "ул. Розыбакиева, 247", "Чайник", day(4), TimeSlot.MORNING, "1005");
        toTransit(order, dispatcher, ivan, at(4, 9, 0));
        fail(order, ivan, FailureReason.ABSENT, at(4, 12, 0));
        retry(order, dispatcher, ivan, day(3), TimeSlot.MORNING, at(3, 8, 0));
        toTransit(order, dispatcher, ivan, at(3, 9, 0));
        fail(order, ivan, FailureReason.NO_ANSWER, at(3, 12, 30));
        retry(order, dispatcher, ivan, day(2), TimeSlot.MORNING, at(2, 8, 0));
        toTransit(order, dispatcher, ivan, at(2, 9, 0));
        fail(order, ivan, FailureReason.ABSENT, at(2, 12, 45));
        change(order, OrderStatus.RETURNED, dispatcher, "Три неудачные попытки", at(2, 17, 0));

        // Не вручена, ждёт решения диспетчера
        order = order(client2, "Жанна Ахметова", "ул. Жандосова, 58", "Витамины", day(1), TimeSlot.EVENING, "1006");
        toTransit(order, dispatcher, askar, at(1, 18, 0));
        fail(order, askar, FailureReason.WRONG_ADDRESS, at(1, 21, 0));

        // Отменена клиентом
        order = order(client2, "Руслан Цой", "пр. Достык, 85", "Маски", today, TimeSlot.MORNING, "1007");
        change(order, OrderStatus.CANCELLED, client2, "Заказ оформлен повторно", now.minus(Duration.ofHours(5)));

        // Новые: просроченная, на сегодня и на завтра
        order(client, "Елена Югай", "ул. Гоголя, 73", "Посуда", day(1), TimeSlot.MORNING, "1008");
        order(client, "Тимур Нургалиев", "ул. Байтурсынова, 126", "Настольная лампа", today, TimeSlot.EVENING, "1009");
        order(client2, "Асель Калиева", "мкр. Орбита-3, 14", "Косметика", today.plusDays(1), TimeSlot.MORNING, "1010");

        // Заявки Ивана на сегодня в трёх рабочих статусах
        order = order(client, "Сауле Бекова", "пр. Аль-Фараби, 77/8", "Подарочный набор", today, TimeSlot.EVENING, "1011");
        assign(order, dispatcher, ivan, now.minus(Duration.ofMinutes(90)));
        order = order(client2, "Виктор Пак", "ул. Тимирязева, 42", "Аптечка", today, TimeSlot.EVENING, "1012");
        assign(order, dispatcher, ivan, now.minus(Duration.ofMinutes(85)));
        change(order, OrderStatus.PICKED_UP, ivan, null, now.minus(Duration.ofMinutes(50)));
        order = order(client, "Гульнара Есенова", "ул. Кабанбай батыра, 164", "Плед", today, TimeSlot.EVENING, "1234");
        toTransit(order, dispatcher, ivan, now.minus(Duration.ofMinutes(45)));

        // Заявка Аскара на завтра
        order = order(client, "Нурлан Сеитов", "ул. Навои, 208", "Рюкзак", today.plusDays(1), TimeSlot.AFTERNOON, "1014");
        assign(order, dispatcher, askar, now.minus(Duration.ofMinutes(30)));

        log.info("Созданы тестовые данные, пароль всех учётных записей: {}", PASSWORD);
    }

    private User user(String name, String login, Role role) {
        return users.save(new User(name, login, passwordEncoder.encode(PASSWORD), "+77010000000", role));
    }

    private DeliveryOrder order(User client, String recipient, String address, String cargo, LocalDate date,
                                TimeSlot slot, String code) {
        // Заявка создана за день до доставки, но не в будущем
        Instant planned = date.minusDays(1).atTime(12, 0).atZone(clock.getZone()).toInstant();
        Instant latest = clock.instant().minus(Duration.ofHours(6));
        Instant createdAt = planned.isBefore(latest) ? planned : latest;

        DeliveryOrder order = new DeliveryOrder();
        order.setNumber("TMS-%06d".formatted(orders.nextNumber()));
        order.setClient(client);
        order.setRecipientName(recipient);
        order.setRecipientPhone("+7702555" + code);
        order.setAddress(address);
        order.setCargo(cargo);
        order.setPlaces(1);
        order.setWeightKg(new BigDecimal("1.50"));
        order.setDeliveryDate(date);
        order.setTimeSlot(slot);
        order.setStatus(OrderStatus.NEW);
        order.setDeliveryCode(code);
        order.setTrackingKey("demo-" + Base64.getUrlEncoder().withoutPadding().encodeToString(code.getBytes()));
        order.setCreatedAt(createdAt);
        orders.save(order);
        history.save(new StatusHistory(order, null, OrderStatus.NEW, client, createdAt, "Заявка создана"));
        return order;
    }

    private void assign(DeliveryOrder order, User dispatcher, User courier, Instant at) {
        order.setCourier(courier);
        change(order, OrderStatus.ASSIGNED, dispatcher, "Курьер: " + courier.getName(), at);
    }

    /** Проводит заявку до статуса «В пути»; если курьер уже назначен, начинает с получения на складе. */
    private void toTransit(DeliveryOrder order, User dispatcher, User courier, Instant at) {
        if (order.getStatus() == OrderStatus.NEW) {
            assign(order, dispatcher, courier, at.minus(Duration.ofMinutes(60)));
        }
        change(order, OrderStatus.PICKED_UP, courier, null, at.minus(Duration.ofMinutes(10)));
        change(order, OrderStatus.IN_TRANSIT, courier, null, at);
    }

    private void retry(DeliveryOrder order, User dispatcher, User courier, LocalDate date, TimeSlot slot, Instant at) {
        order.setDeliveryDate(date);
        order.setTimeSlot(slot);
        order.setCourier(courier);
        change(order, OrderStatus.ASSIGNED, dispatcher, "Попытка %d: %s, курьер %s"
                .formatted(order.getFailedAttempts() + 1, slot.getTitle(), courier.getName()), at);
    }

    private void deliver(DeliveryOrder order, User courier, Instant at) {
        attempts.save(DeliveryAttempt.byCode(order, at));
        order.setDeliveredAt(at);
        change(order, OrderStatus.DELIVERED, courier, "Вручено по коду", at);
    }

    private void deliverWithPhoto(DeliveryOrder order, User courier, String acceptedBy, Instant at) {
        attempts.save(DeliveryAttempt.withPhoto(order, acceptedBy, Photo.of(samplePhoto()), at));
        order.setDeliveredAt(at);
        order.setDeliveredWithoutCode(true);
        change(order, OrderStatus.DELIVERED, courier, "Вручено без кода, принял: " + acceptedBy, at);
    }

    private void fail(DeliveryOrder order, User courier, FailureReason reason, Instant at) {
        attempts.save(DeliveryAttempt.failed(order, reason, null, at));
        order.setFailedAttempts(order.getFailedAttempts() + 1);
        change(order, OrderStatus.NOT_DELIVERED, courier, reason.getTitle(), at);
    }

    private void change(DeliveryOrder order, OrderStatus status, User actor, String comment, Instant at) {
        OrderStatus previous = order.getStatus();
        order.setStatus(status);
        history.save(new StatusHistory(order, previous, status, actor, at, comment));
    }

    private LocalDate day(int daysAgo) {
        return LocalDate.now(clock).minusDays(daysAgo);
    }

    private Instant at(int daysAgo, int hour, int minute) {
        return day(daysAgo).atTime(hour, minute).atZone(clock.getZone()).toInstant();
    }

    /** Условное изображение коробки вместо настоящего снимка. */
    private static byte[] samplePhoto() {
        BufferedImage image = new BufferedImage(480, 360, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(0xDDE3E8));
        g.fillRect(0, 0, 480, 360);
        g.setColor(new Color(0xB9864F));
        g.fillRect(120, 110, 240, 180);
        g.setColor(new Color(0xE3C79C));
        g.fillRect(225, 110, 30, 180);
        g.dispose();
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
