package com.vahid.microservices.auth.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;

// کلید امضای توکن‌ها — این بار RSA نامتقارن (RS256)، نه HS256 درس ۵.
// تفاوت مهم: در HS256 یک کلید مشترک بود و هرکس می‌خواست امضا را چک کند،
// باید همان راز را می‌داشت (پس گیت‌وی هم به Vault وصل بود).
// در RS256 کلید خصوصی فقط همین‌جا (در Vault) می‌ماند و کلید عمومی از راه
// JWKS (مسیر /oauth2/jwks) به همه داده می‌شود — چک‌کردن امضا راز نمی‌خواهد.
// مقدار uaa-signing-key از Vault می‌آید: spring.config.import: vault://secret/uaa
// در application.yml فقط «آدرس Vault» و «مسیر راز» نوشته شده، نه خود کلید.
// اگر Vault بالا نباشد یا راز را نداشته باشد، برنامه در استارتاپ می‌ایستد (fail fast).
@Component
public class JwtKeyProvider {

    private static final Logger log = LoggerFactory.getLogger(JwtKeyProvider.class);

    // کلید خصوصی RSA به‌صورت Base64 از بایت‌های DER (قالب PKCS8) در Vault ذخیره شده؛
    // scripts/seed-vault.sh آن را با openssl می‌سازد و در secret/uaa می‌گذارد.
    private final String privateKeyBase64;

    private RSAKey rsaKey;

    public JwtKeyProvider(@Value("${uaa-signing-key}") String privateKeyBase64) {
        this.privateKeyBase64 = privateKeyBase64;
    }

    @PostConstruct
    public void init() throws Exception {
        // قدم ۱: Base64 را باز کن تا بایت‌های DER کلید خصوصی به دست بیاید.
        byte[] der = Base64.getDecoder().decode(privateKeyBase64);

        // قدم ۲: از بایت‌ها، شیء کلید خصوصی RSA بساز (قالب PKCS8 همان قالبی است
        // که openssl با -outform DER تولید می‌کند).
        KeyFactory keyFactory = KeyFactory.getInstance("RSA");
        RSAPrivateCrtKey privateKey = (RSAPrivateCrtKey) keyFactory.generatePrivate(
                new PKCS8EncodedKeySpec(der));

        // قدم ۳: کلید عمومی را از روی کلید خصوصی دربیاور — در RSA کلید عمومی
        // از دو عدد ساخته می‌شود (modulus و publicExponent) که هر دو داخل
        // کلید خصوصی CRT هم هستند؛ پس لازم نیست جداگانه در Vault نگهش داریم.
        RSAPublicKey publicKey = (RSAPublicKey) keyFactory.generatePublic(
                new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent()));

        // قدم ۴: هر دو را در یک JWK بگذار. kid یعنی «شناسه‌ی کلید» — توکن با همین
        // kid امضا می‌شود و چک‌کننده از JWKS کلید عمومیِ هم‌شناسه را برمی‌دارد.
        // kid را از خود کلید حساب می‌کنیم (thumbprint) تا با عوض‌شدن کلید، خودش عوض شود.
        RSAKey unsigned = new RSAKey.Builder(publicKey).privateKey(privateKey).build();
        this.rsaKey = new RSAKey.Builder(publicKey)
                .privateKey(privateKey)
                .keyID(unsigned.computeThumbprint().toString())
                .build();

        // فقط اندازه‌ی کلید را لاگ می‌کنیم — هرگز خود کلید را لاگ نکن!
        log.info("کلید خصوصی RSA از Vault خوانده شد ({} بیت، kid={})",
                privateKey.getModulus().bitLength(), rsaKey.getKeyID());
    }

    // منبع کلید برای Authorization Server: با کلید خصوصی امضا می‌کند و
    // کلید عمومی را در JWKS منتشر می‌کند (بخش خصوصی هرگز بیرون نمی‌رود).
    public JWKSource<SecurityContext> jwkSource() {
        return new ImmutableJWKSet<>(new JWKSet(rsaKey));
    }
}
