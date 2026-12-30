package kz.tms.user;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Role {
    CLIENT("Клиент", "/client/orders"),
    DISPATCHER("Диспетчер", "/dispatcher"),
    COURIER("Курьер", "/courier"),
    ADMIN("Администратор", "/admin/users");

    private final String title;
    private final String homeUrl;
}
