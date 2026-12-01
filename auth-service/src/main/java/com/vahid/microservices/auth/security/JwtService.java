package com.vahid.microservices.auth.security;

import io.jsonwebtoken.Jwts;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

// فقط «امضا» می‌کند — اعتبارسنجی توکن کار گیت‌وی است، نه این سرویس.
// توکن ۱ ساعت اعتبار دارد؛ بعد از آن گیت‌وی آن را رد می‌کند و کاربر باید دوباره لاگین کند.
@Component
public class JwtService {

    private final JwtKeyProvider keys;

    public JwtService(JwtKeyProvider keys) {
        this.keys = keys;
    }

    // یک JWT می‌سازد: subject = نام کاربری، iat = حالا، exp = یک ساعت بعد.
    // امضا با همان کلیدی است که گیت‌وی از Vault خوانده — پس گیت‌وی می‌تواند
    // امضا را تایید کند بدون اینکه خودش توکن را ساخته باشد.
    public String createToken(String username) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(username)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(1, ChronoUnit.HOURS)))
                .signWith(keys.secretKey())
                .compact();
    }
}
