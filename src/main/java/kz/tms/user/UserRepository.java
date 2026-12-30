package kz.tms.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByLoginIgnoreCase(String login);

    boolean existsByLoginIgnoreCase(String login);

    boolean existsByIdAndRoleAndActiveTrue(Long id, Role role);

    List<User> findByRoleOrderByName(Role role);

    List<User> findByRoleAndActiveTrueOrderByName(Role role);

    List<User> findAllByOrderByRoleAscNameAsc();
}
