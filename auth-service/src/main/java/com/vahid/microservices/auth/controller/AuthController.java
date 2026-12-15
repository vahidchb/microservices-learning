package com.vahid.microservices.auth.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;

// در درس ۵ اینجا POST /login بود و نام کاربری/رمز را خودمان چک می‌کردیم.
// حالا لاگین کار Spring Security است (فرم لاگین + BCrypt) و صدور توکن
// کار Authorization Server — این کنترلر فقط دو کار کوچک دارد:
// ۱) صفحه‌ی لاگین فارسی ما را نشان بدهد (templates/login.html)
// ۲) /health برای اینکه بفهمیم UAA بالاست
// @Controller یعنی خروجی متدها «نام قالب» است، نه JSON —
// برای همین روی health حاشیه‌ی @ResponseBody گذاشتیم.
@Controller
public class AuthController {

    // صفحه‌ی لاگین مرکزی (SSO) — تنها صفحه‌ی لاگین کل سیستم.
    // وقتی کاربر لاگین نکرده باشد و Angular او را به /oauth2/authorize بفرستد،
    // اسپرینگ او را به اینجا می‌آورد؛ بعد از لاگین موفق، خودش برمی‌گردد
    // به همان درخواست authorize و کد را به Angular تحویل می‌دهد.
    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/health")
    @ResponseBody
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "uaa");
    }
}
