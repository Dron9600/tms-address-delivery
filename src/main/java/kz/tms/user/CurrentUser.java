package kz.tms.user;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/** Пользователь текущей сессии. */
public record CurrentUser(Long id, String name, String login, String passwordHash, Role role, boolean active)
        implements UserDetails {

    public static CurrentUser of(User user) {
        return new CurrentUser(user.getId(), user.getName(), user.getLogin(), user.getPasswordHash(),
                user.getRole(), user.isActive());
    }

    public boolean is(Role expected) {
        return role == expected;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getUsername() {
        return login;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }

    /** Хеш пароля не должен попасть в журнал. */
    @Override
    public String toString() {
        return "CurrentUser[" + id + ", " + login + ", " + role + "]";
    }
}
