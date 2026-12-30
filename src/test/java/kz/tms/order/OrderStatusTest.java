package kz.tms.order;

import kz.tms.user.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

class OrderStatusTest {

    @Test
    @DisplayName("Разрешены только переходы из согласованной таблицы")
    void transitionsMatchRequirements() {
        Set<String> actual = new TreeSet<>();
        for (OrderStatus from : OrderStatus.values()) {
            for (OrderStatus to : OrderStatus.values()) {
                for (Role role : Role.values()) {
                    if (from.canChangeTo(to, role)) {
                        actual.add(from.getTitle() + " → " + to.getTitle() + ": " + role.getTitle());
                    }
                }
            }
        }
        assertThat(actual).containsExactlyInAnyOrder(
                "Новая → Назначена: Диспетчер",
                "Назначена → Новая: Диспетчер",
                "Новая → Отменена: Клиент",
                "Новая → Отменена: Диспетчер",
                "Назначена → Отменена: Диспетчер",
                "Назначена → Забрана: Курьер",
                "Забрана → В пути: Курьер",
                "В пути → Вручена: Курьер",
                "В пути → Не вручена: Курьер",
                "Не вручена → Назначена: Диспетчер",
                "Не вручена → Возврат: Диспетчер");
    }
}
