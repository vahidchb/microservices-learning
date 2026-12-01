package com.vahid.microservices.gateway.security;

import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;

// کلید امضای JWT را از Vault می‌خواند — همان رازی که auth-service می‌خواند.
// این کلاس عمداً کپیِ JwtKeyProvider سرویس auth است (قانون پروژه: سرویس‌ها
// کد مشترک ندارند). اگر کلید در دو جا فرق کند، توکن‌ها رد می‌شوند —
// چون هر دو از همان یک راز در Vault می‌خوانند، همیشه یکی‌اند.
@Component
public class JwtKeyProvider {

    private static final Logger log = LoggerFactory.getLogger(JwtKeyProvider.class);

    private final String signingKeyBase64;

    private SecretKey secretKey;

    public JwtKeyProvider(@Value("${signing-key}") String signingKeyBase64) {
        this.signingKeyBase64 = signingKeyBase64;
    }

    @PostConstruct
    public void init() {
        byte[] keyBytes = Decoders.BASE64.decode(signingKeyBase64);
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        // فقط طول کلید را لاگ می‌کنیم — هرگز خود کلید را لاگ نکن!
        log.info("کلید امضای JWT از Vault خوانده شد (طول کلید: {} بیت)", keyBytes.length * 8);
    }

    public SecretKey secretKey() {
        return secretKey;
    }
}
