package kz.tms.user;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "app_user")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;

    private String name;
    private String login;
    private String passwordHash;
    private String phone;

    @Enumerated(EnumType.STRING)
    private Role role;

    private boolean active = true;

    public User(String name, String login, String passwordHash, String phone, Role role) {
        this.name = name;
        this.login = login;
        this.passwordHash = passwordHash;
        this.phone = phone;
        this.role = role;
    }
}
