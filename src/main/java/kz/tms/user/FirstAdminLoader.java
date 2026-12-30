package kz.tms.user;

import kz.tms.config.TmsProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Без профиля demo в пустой базе нет пользователей, поэтому первый администратор берётся из настроек. */
@Slf4j
@Component
@Profile("!demo")
@RequiredArgsConstructor
public class FirstAdminLoader implements ApplicationRunner {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TmsProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        if (!StringUtils.hasText(properties.adminLogin()) || !StringUtils.hasText(properties.adminPassword())) {
            log.warn("В базе нет пользователей. Задайте TMS_ADMIN_LOGIN и TMS_ADMIN_PASSWORD или включите профиль demo.");
            return;
        }
        users.save(new User("Администратор", properties.adminLogin(),
                passwordEncoder.encode(properties.adminPassword()), null, Role.ADMIN));
        log.info("Создан первый администратор {}", properties.adminLogin());
    }
}
