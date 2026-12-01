package com.vahid.microservices.auth.controller;

import com.vahid.microservices.auth.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// لاگین: نام کاربری + رمز می‌گیرد، JWT برمی‌گرداند.
// کاربر دموی ثابت است — فقط برای آموزش! در سیستم واقعی کاربر و رمز از
// دیتابیس/سرویس کاربر می‌آید و رمز هش‌شده مقایسه می‌شود، نه متن ساده.
@RestController
public class AuthController {

    // کاربر دمو — هرگز یک رمز واقعی را اینجا ننویس
    private static final String DEMO_USERNAME = "vahid";
    private static final String DEMO_PASSWORD = "1234";

    private final JwtService jwtService;

    public AuthController(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    public record LoginRequest(String username, String password) { }

    public record LoginResponse(String token) { }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        if (request.username() == null || request.password() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "نام کاربری و رمز لازم است"));
        }
        if (DEMO_USERNAME.equals(request.username()) && DEMO_PASSWORD.equals(request.password())) {
            String token = jwtService.createToken(request.username());
            return ResponseEntity.ok(new LoginResponse(token));
        }
        // عمداً نمی‌گوییم کدام‌یک اشتباه است (نام کاربری یا رمز) — اطلاعات به مهاجم نده
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "نام کاربری یا رمز اشتباه است"));
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
