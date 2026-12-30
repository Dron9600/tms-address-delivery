package kz.tms.user;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LoginService implements UserDetailsService {

    private final UserRepository users;

    @Override
    public UserDetails loadUserByUsername(String login) {
        return users.findByLoginIgnoreCase(login.trim())
                .map(CurrentUser::of)
                .orElseThrow(() -> new UsernameNotFoundException("Пользователь не найден"));
    }
}
