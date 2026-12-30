package kz.tms.user;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/users")
@RequiredArgsConstructor
public class AdminController {

    private final UserService userService;

    @GetMapping
    String list(@ModelAttribute("form") UserForm form, Model model) {
        return page(model);
    }

    @PostMapping
    String create(@Valid @ModelAttribute("form") UserForm form, BindingResult errors, Model model,
                  RedirectAttributes redirect) {
        if (!errors.hasFieldErrors("login") && userService.loginTaken(form.getLogin())) {
            errors.rejectValue("login", "taken", "Логин уже занят");
        }
        if (errors.hasErrors()) {
            return page(model);
        }
        User user = userService.create(form);
        redirect.addFlashAttribute("notice", "Пользователь " + user.getLogin() + " создан");
        return "redirect:/admin/users";
    }

    @PostMapping("/{userId}/active")
    String setActive(@AuthenticationPrincipal CurrentUser me, @PathVariable Long userId,
                     @RequestParam boolean active, RedirectAttributes redirect) {
        userService.setActive(me, userId, active);
        redirect.addFlashAttribute("notice", active ? "Пользователь разблокирован" : "Пользователь заблокирован");
        return "redirect:/admin/users";
    }

    @PostMapping("/{userId}/role")
    String changeRole(@AuthenticationPrincipal CurrentUser me, @PathVariable Long userId,
                      @RequestParam Role role, RedirectAttributes redirect) {
        userService.changeRole(me, userId, role);
        redirect.addFlashAttribute("notice", "Роль изменена");
        return "redirect:/admin/users";
    }

    private String page(Model model) {
        model.addAttribute("users", userService.all());
        model.addAttribute("roles", Role.values());
        return "admin/users";
    }
}
