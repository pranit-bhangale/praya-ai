package com.pranit.praya.security.internal.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the custom monochrome login and logout confirmation pages without requiring a template engine.
 */
@Controller
public class AuthPageController {

    @GetMapping("/login")
    public String loginPage() {
        return "forward:/login.html";
    }

    @GetMapping("/logout")
    public String logoutPage() {
        return "forward:/logout.html";
    }
}
