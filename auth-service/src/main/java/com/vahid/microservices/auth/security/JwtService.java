package com.vahid.microservices.auth.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.stereotype.Component;

import java.util.List;

// در درس ۵ این کلاس خودش JWT می‌ساخت و امضا می‌کرد (با JJWT).
// حالا ساختن و امضای توکن کار خودِ Authorization Server است؛
// این کلاس فقط «ادعاهای اضافه» (claims) را به توکن اضافه می‌کند —
// به این کار Token Customizer می‌گویند.
// ادعاهای استاندارد (sub, iss, exp, scope, aud و...) را خود اسپرینگ می‌گذارد؛
// ما فقط اسم کاربر و نقش‌هایش را اضافه می‌کنیم تا سرویس‌ها و Angular
// بدون پرسیدن از UAA بدانند این توکن مال کیست و چه نقشی دارد.
@Component
public class JwtService implements OAuth2TokenCustomizer<JwtEncodingContext> {

    @Override
    public void customize(JwtEncodingContext context) {
        Authentication principal = context.getPrincipal();
        String username = principal.getName();

        // نام کاربر در هر دو توکن: در access_token برای سرویس‌ها،
        // در id_token برای Angular (که اسم را بالای داشبورد نشان می‌دهد).
        // ادعای name جزو scope=profile است که Angular درخواستش می‌کند.
        context.getClaims().claim("name", username);

        // نقش‌ها فقط در access_token: سرویس‌ها اگر روزی خواستند
        // دسترسی را بر اساس نقش محدود کنند، از همین ادعا می‌خوانند.
        // ROLE_USER را به USER تبدیل می‌کنیم (پیشوند ROLE_ قرارداد داخلی اسپرینگ است).
        if (OAuth2TokenType.ACCESS_TOKEN.equals(context.getTokenType())) {
            List<String> roles = principal.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .map(authority -> authority.replaceFirst("^ROLE_", ""))
                    .toList();
            context.getClaims().claim("roles", roles);
        }

        // id_token «کارت شناسایی» کاربر برای Angular است (OpenID Connect)؛
        // preferred_username همان نام کاربری لاگین است.
        if (OidcParameterNames.ID_TOKEN.equals(context.getTokenType().getValue())) {
            context.getClaims().claim("preferred_username", username);
        }
    }
}
