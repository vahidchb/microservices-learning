package com.vahid.microservices.auth.config;

import com.vahid.microservices.auth.security.JwtKeyProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.authorization.client.InMemoryRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.config.annotation.web.configuration.OAuth2AuthorizationServerConfiguration;
import org.springframework.security.oauth2.server.authorization.config.annotation.web.configurers.OAuth2AuthorizationServerConfigurer;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

// قلب UAA — تنظیمات Authorization Server استاندارد (OAuth2 + OpenID Connect).
// سه زنجیره‌ی امنیتی داریم و ترتیبشان مهم است (@Order):
//  ۱) زنجیره‌ی خودِ Authorization Server: مسیرهای /oauth2/* و /.well-known/* و /userinfo
//  ۲) زنجیره‌ی پیش‌فرض: صفحه‌ی لاگین و بقیه‌ی مسیرها
// به‌علاوه: کلاینت ثبت‌شده (Angular)، کاربر دمو، کلید امضا و آدرس issuer.
@Configuration
public class AuthorizationServerConfig {

    // زنجیره‌ی ۱ — مسیرهای استاندارد OAuth2/OIDC:
    //   GET  /oauth2/authorize          شروع لاگین (Angular کاربر را اینجا می‌فرستد)
    //   POST /oauth2/token              تبدیل کد به توکن
    //   GET  /oauth2/jwks               کلید عمومی برای چک‌کردن امضا
    //   GET  /.well-known/openid-configuration   سند discovery (نقشه‌ی همه‌ی آدرس‌ها)
    //   GET  /userinfo                  مشخصات کاربر با access_token
    //   GET  /connect/logout            خروج مرکزی (end_session)
    // همه‌ی این‌ها را خود اسپرینگ پیاده کرده؛ ما فقط روشنشان می‌کنیم.
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public SecurityFilterChain authorizationServerSecurityFilterChain(HttpSecurity http) throws Exception {
        OAuth2AuthorizationServerConfigurer authorizationServerConfigurer =
                OAuth2AuthorizationServerConfigurer.authorizationServer();

        http
                // این زنجیره فقط روی مسیرهای Authorization Server اجرا شود
                .securityMatcher(authorizationServerConfigurer.getEndpointsMatcher())
                // OIDC را روشن کن (discovery + userinfo + id_token + خروج مرکزی)
                .with(authorizationServerConfigurer, configurer -> configurer
                        .oidc(Customizer.withDefaults()))
                .authorizeHttpRequests(authorize -> authorize
                        .anyRequest().authenticated())
                // کاربر لاگین‌نکرده را به صفحه‌ی لاگین خودمان بفرست (نه خطای 401 خشک) —
                // این همان لحظه‌ای است که SSO اتفاق می‌افتد: مرورگر می‌رود صفحه‌ی UAA.
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(new LoginUrlAuthenticationEntryPoint("/login")))
                // Angular از مبدأ دیگری (:4200) کد را به /oauth2/token می‌فرستد؛
                // بدون CORS مرورگر جواب را دور می‌اندازد (همان درس CORS درس ۶)
                .cors(Customizer.withDefaults());

        return http.build();
    }

    // زنجیره‌ی ۲ — بقیه‌ی مسیرها: صفحه‌ی لاگین و health عمومی‌اند،
    // هر چیز دیگری لاگین می‌خواهد. فرم لاگین همان صفحه‌ی فارسی ماست.
    @Bean
    @Order(2)
    public SecurityFilterChain defaultSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/login", "/health").permitAll()
                        .anyRequest().authenticated())
                // فرم لاگین: GET /login صفحه را نشان می‌دهد، POST /login رمز را چک می‌کند.
                // چک‌کردن رمز با BCrypt و ساختن نشست (session cookie) کار خود اسپرینگ است؛
                // همین نشست است که باعث می‌شود بار دوم دیگر رمز نپرسد (SSO).
                .formLogin(form -> form
                        .loginPage("/login")
                        .permitAll())
                .cors(Customizer.withDefaults());

        return http.build();
    }

    // کلاینت ثبت‌شده — یعنی «برنامه‌ای که اجازه دارد کاربر را برای لاگین بفرستد».
    // اینجا فقط Angular است. کلاینت «عمومی» (public) است: راز (client_secret) ندارد،
    // چون کدش در مرورگر کاربر اجرا می‌شود و راز آنجا لو می‌رود؛
    // به‌جای راز، PKCE اجباری است (requireProofKey) — در درس ۷ توضیحش داده‌ایم.
    @Bean
    public RegisteredClientRepository registeredClientRepository(PasswordEncoder passwordEncoder) {
        RegisteredClient angularApp = RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId("angular-app")
                // بدون راز: احراز هویت کلاینت با PKCE انجام می‌شود، نه client_secret
                .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                // فقط جریان Authorization Code — استاندارد امروز برای برنامه‌های وب
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                // بعد از لاگین، کد فقط به همین آدرس برگردانده می‌شود (لیست سفید دقیق)؛
                // اگر آدرس دیگری درخواست شود، UAA رد می‌کند — جلوی دزدیدن کد را می‌گیرد
                .redirectUri("http://localhost:4200/callback")
                // بعد از خروج مرکزی، کاربر به همین آدرس برمی‌گردد
                .postLogoutRedirectUri("http://localhost:4200/")
                // openid یعنی «لاگین OIDC می‌خواهم» (id_token بده)،
                // profile یعنی «اسم کاربر را هم بده» (ادعای name)
                .scope(OidcScopes.OPENID)
                .scope(OidcScopes.PROFILE)
                .clientSettings(ClientSettings.builder()
                        // PKCE اجباری: بدون code_verifier درست، توکن داده نمی‌شود
                        .requireProofKey(true)
                        // صفحه‌ی رضایت (consent) نمی‌خواهیم — برنامه‌ی خودمان است
                        .requireAuthorizationConsent(false)
                        .build())
                .tokenSettings(TokenSettings.builder()
                        // access_token یک ساعت اعتبار دارد؛ بعدش کاربر دوباره
                        // از راه UAA لاگین می‌کند (refresh token را عمداً در نسخه‌ی اول
                        // نگذاشتیم تا جریان ساده بماند — در درس ۷ گفته‌ایم چرا)
                        .accessTokenTimeToLive(Duration.ofHours(1))
                        .build())
                .build();

        // در حافظه نگه می‌داریم — فقط برای آموزش؛ در سیستم واقعی کلاینت‌ها در دیتابیس‌اند
        // کلاینت داخلی سرویس‌ها (درس ۸): payment-service با Client Credentials توکن می‌گیرد
        // تا وقتی از راه RabbitMQ بیدار می‌شود و توکن کاربر ندارد، بتواند از حساب کم کند.
        // راز از متغیر محیطی می‌آید؛ در پروداکشن جایش Vault است، نه مقدار پیش‌فرض.
        RegisteredClient internalService = RegisteredClient.withId(UUID.randomUUID().toString())
                .clientId("internal-service")
                .clientSecret(passwordEncoder.encode(
                        System.getenv().getOrDefault("INTERNAL_CLIENT_SECRET", "internal-secret")))
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .scope("internal")
                .tokenSettings(TokenSettings.builder()
                        .accessTokenTimeToLive(Duration.ofMinutes(10))
                        .build())
                .build();

        return new InMemoryRegisteredClientRepository(angularApp, internalService);
    }

    // کاربران دمو — فقط برای آموزش! رمز با BCrypt هش شده، نه متن ساده.
    // هر کاربر در account-service چند حساب دارد و یکی از آن‌ها پیش‌فرض است؛
    // نام کاربری همین‌جا (sub توکن) صاحب سفارش و حساب‌هاست.
    // در سیستم واقعی کاربرها از دیتابیس/سرویس کاربر می‌آیند و اینجا فقط خوانده می‌شوند.
    @Bean
    public UserDetailsService userDetailsService(PasswordEncoder passwordEncoder) {
        UserDetails vahid = User.withUsername("vahid")
                .password(passwordEncoder.encode("1234"))
                .roles("USER")
                .build();
        UserDetails sara = User.withUsername("sara")
                .password(passwordEncoder.encode("1234"))
                .roles("USER")
                .build();
        UserDetails ali = User.withUsername("ali")
                .password(passwordEncoder.encode("1234"))
                .roles("USER")
                .build();
        return new InMemoryUserDetailsManager(vahid, sara, ali);
    }

    // BCrypt: الگوریتم استاندارد هش رمز — هر بار خروجی متفاوتی می‌دهد (salt دارد)
    // و چک‌کردنش عمداً کند است تا حدس‌زدن رمز سخت شود.
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // منبع کلید امضا: کلید خصوصی RSA از Vault (JwtKeyProvider) —
    // Authorization Server با آن امضا می‌کند و کلید عمومی را در JWKS منتشر می‌کند.
    @Bean
    public com.nimbusds.jose.jwk.source.JWKSource<com.nimbusds.jose.proc.SecurityContext> jwkSource(
            JwtKeyProvider keyProvider) {
        return keyProvider.jwkSource();
    }

    // رمزگشای توکن برای خود UAA (مثلاً مسیر /userinfo باید access_token را چک کند)
    @Bean
    public JwtDecoder jwtDecoder(JwtKeyProvider keyProvider) {
        return OAuth2AuthorizationServerConfiguration.jwtDecoder(keyProvider.jwkSource());
    }

    // آدرس issuer — «هویت» این UAA که داخل همه‌ی توکن‌ها نوشته می‌شود (ادعای iss).
    // ثابت است و مرورگر و سرویس‌ها از همین آدرس سند discovery را می‌خوانند؛
    // برای همین از راه گیت‌وی/Eureka نمی‌رویم: issuer باید یک آدرس پایدار و معلوم باشد
    // (در محیط واقعی مثل https://sso.example.com).
    @Bean
    public AuthorizationServerSettings authorizationServerSettings() {
        return AuthorizationServerSettings.builder()
                .issuer("http://localhost:8084")
                .build();
    }

    // CORS برای مسیرهای UAA که Angular مستقیم صدا می‌زند (token و userinfo).
    // فقط مبدأ خود Angular مجاز است، نه همه‌ی اینترنت.
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(List.of("http://localhost:4200", "http://127.0.0.1:4200"));
        configuration.setAllowedMethods(List.of(
                HttpMethod.GET.name(), HttpMethod.POST.name(), HttpMethod.OPTIONS.name()));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        // کوکی نشست لاگین روی خود UAA است و Angular به آن نیاز ندارد؛
        // پس allowCredentials لازم نیست (امن‌تر هم هست)
        configuration.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/oauth2/**", configuration);
        source.registerCorsConfiguration("/userinfo", configuration);
        source.registerCorsConfiguration("/.well-known/**", configuration);
        return source;
    }
}
