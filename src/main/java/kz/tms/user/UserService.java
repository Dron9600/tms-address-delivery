package kz.tms.user;

import kz.tms.common.NotFoundException;
import kz.tms.common.Phones;
import kz.tms.common.RuleViolationException;
import kz.tms.order.OrderRepository;
import kz.tms.order.OrderStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class UserService {

    private final UserRepository users;
    private final OrderRepository orders;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public List<User> all() {
        return users.findAllByOrderByRoleAscNameAsc();
    }

    @Transactional(readOnly = true)
    public boolean loginTaken(String login) {
        return users.existsByLoginIgnoreCase(login);
    }

    public User create(UserForm form) {
        if (loginTaken(form.getLogin())) {
            throw new RuleViolationException("Логин уже занят");
        }
        return users.save(new User(form.getName().trim(), form.getLogin(),
                passwordEncoder.encode(form.getPassword()), Phones.normalize(form.getPhone()), form.getRole()));
    }

    public void setActive(CurrentUser admin, Long userId, boolean active) {
        User user = otherUser(admin, userId);
        // Иначе отправление останется на руках у курьера, который не может войти
        if (!active && orders.existsByCourierIdAndStatusIn(userId, OrderStatus.WITH_COURIER)) {
            throw new RuleViolationException("У курьера на руках есть отправления. Сначала он должен их вручить или вернуть.");
        }
        user.setActive(active);
    }

    public void changeRole(CurrentUser admin, Long userId, Role role) {
        User user = otherUser(admin, userId);
        if (user.getRole() == role) {
            return;
        }
        if (orders.existsByCourierIdAndStatusIn(userId, OrderStatus.UNFINISHED)
                || orders.existsByClientIdAndStatusIn(userId, OrderStatus.UNFINISHED)) {
            throw new RuleViolationException("Роль нельзя сменить, пока у пользователя есть незавершённые заявки.");
        }
        user.setRole(role);
    }

    private User otherUser(CurrentUser admin, Long userId) {
        if (admin.id().equals(userId)) {
            throw new RuleViolationException("Свою учётную запись изменить нельзя.");
        }
        return users.findById(userId).orElseThrow(NotFoundException::new);
    }
}
