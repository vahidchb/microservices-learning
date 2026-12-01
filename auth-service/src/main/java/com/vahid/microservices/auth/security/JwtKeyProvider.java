package com.vahid.microservices.auth.security;

import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;

// کلید امضای JWT را از Vault می‌خواند — نه از فایل، نه از کد.
// مقدار signing-key از Vault می‌آید: spring.config.import: vault://secret/jwt
// در application.yml فقط «آدرس Vault» و «مسیر راز» نوشته شده، نه خود کلید.
// اگر Vault بالا نباشد یا راز را نداشته باشد، برنامه در استارتاپ با خطای واضح
// می‌ایستد (fail fast) — بهتر از اینکه وسط کار با 500 بفهمیم کلید نیست.
@Component
public class JwtKeyProvider {

    private static final Logger log = LoggerFactory.getLogger(JwtKeyProvider.class);

    // این مقدار از Vault می‌آید (PropertySource که spring-cloud-vault می‌سازد).
    // اگر Vault خوانده نشده باشد، Spring اینجا خطای «placeholder حل نشد» می‌دهد.
    private final String signingKeyBase64;

    private SecretKey secretKey;

    public JwtKeyProvider(@Value("${signing-key}") String signingKeyBase64) {
        this.signingKeyBase64 = signingKeyBase64;
    }

    @PostConstruct
    public void init() {
        // کلید در Vault به‌صورت Base64 ذخیره شده؛ اول decode، بعد کلید HS256 بساز.
        // Keys.hmacShaKeyFor اگر کلید کوتاه‌تر از ۲۵۶ بیت باشد، WeakKeyException می‌دهد —
        // یعنی کلید ضعیف در استارتاپ لو می‌رود، نه وسط امضای توکن.
        byte[] keyBytes = Decoders.BASE64.decode(signingKeyBase64);
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        // فقط طول کلید را لاگ می‌کنیم — هرگز خود کلید را لاگ نکن!
        log.info("کلید امضای JWT از Vault خوانده شد (طول کلید: {} بیت)", keyBytes.length * 8);
    }

    public SecretKey secretKey() {
        return secretKey;
    }
}
