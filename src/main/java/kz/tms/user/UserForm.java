package kz.tms.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import kz.tms.common.Phone;
import lombok.Data;
import lombok.ToString;

@Data
public class UserForm {

    @NotBlank(message = "Укажите имя")
    @Size(max = 150, message = "Не длиннее 150 символов")
    private String name;

    @NotBlank(message = "Укажите логин")
    @Pattern(regexp = "[A-Za-z0-9._-]{3,50}", message = "От 3 до 50 символов: латинские буквы, цифры, точка, дефис, подчёркивание")
    private String login;

    // BCrypt учитывает только первые 72 байта, поэтому кириллица и длинные пароли ограничены
    @NotNull(message = "Укажите пароль")
    @Pattern(regexp = "[\\x21-\\x7E]{8,72}", message = "От 8 до 72 символов: латинские буквы, цифры и знаки без пробелов")
    @ToString.Exclude
    private String password;

    @Phone
    private String phone;

    @NotNull(message = "Выберите роль")
    private Role role;
}
