package kz.tms.common;

import kz.tms.user.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    @GetMapping("/login")
    String login(@AuthenticationPrincipal CurrentUser me) {
        return me == null ? "login" : "redirect:/";
    }

    @GetMapping("/")
    String home(@AuthenticationPrincipal CurrentUser me) {
        return "redirect:" + me.role().getHomeUrl();
    }
}
