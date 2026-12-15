# درس ۵ — Vault + JWT: لاگین با توکن که بین سرویس‌ها شناخته شود

> **وضعیت: ساخته و تست شده و پوش شده در ۲۰۲۶-۱۲-۰۱ (کامیت 6bb5fc1) — روی گیت‌هاب است.**

> **به‌روزرسانی درس ۷:** لاگین این درس (`POST /login` + کلید مشترک HS256 + فیلتر دستی گیت‌وی) با لاگین مرکزی استاندارد UAA/SSO جایگزین شده است — برای لاگین امروز سیستم، `docs/lesson-07-uaa-sso-fa.md` را بخوان. این درس برای فهم پایه‌ی JWT و Vault هنوز خواندنی است.

> این درس را بعد از درس ۴ (ساگا) بخوان؛ احراز هویت روی همان سه سرویس و همان گیت‌وی سوار می‌شود و چیزی از منطق پیام‌ها را عوض نمی‌کند — فقط یک «نگهبان» جلوی در می‌گذارد.

---

## ۱) Vault چیست و چرا راز در application.yml نمی‌ماند؟

تا حالا همه‌ی تنظیمات ما در `application.yml` بود: پورت، آدرس Eureka، آدرس RabbitMQ. این‌ها **تنظیم** هستند، نه **راز** — اگر کسی آن‌ها را ببیند، چیزی به دست نمی‌آورد.

اما کلید امضای JWT فرق دارد: هر کس آن کلید را داشته باشد، می‌تواند **به‌جای هر کاربری** توکن بسازد. اگر کلید در `application.yml` باشد:

- با کد به گیت‌هاب می‌رود (و مخزن ما عمومی است!) و همه می‌بینندش.
- هر کس به کد دسترسی دارد، کلید را دارد.
- برای عوض کردن کلید باید کد را عوض کنی و دوباره دیپلوی کنی.

**Vault** (محصول HashiCorp) یک «گاوصندوق» برای رازهاست: کلید فقط در Vault زندگی می‌کند، سرویس‌ها موقع استارت آن را از Vault می‌خوانند، و هیچ‌وقت در فایل کد یا `application.yml` نوشته نمی‌شود. اگر کلید لو رفت، فقط در Vault عوضش می‌کنی — بدون اینکه کد را دست بزنی. به این می‌گویند **چرخش کلید (key rotation)**.

قیاس: `application.yml` مثل تابلوی اعلانات دفتر است (همه می‌توانند بخوانند)؛ Vault مثل گاوصندوق اتاق مدیر است (فقط با کلید خودش باز می‌شود).

---

## ۲) جریان کلید و توکن — از Vault تا گیت‌وی

```
                    ┌──────────────────────┐
                    │  Vault (dev) :8200   │
                    │  secret/jwt          │
                    │  signing-key = ***** │
                    └──────┬───────┬───────┘
                           │       │
              استارتاپ: خواندن کلید │ استارتاپ: خواندن کلید
                           │       │
                    ┌──────▼───┐ ┌─▼────────────┐
                    │ auth-    │ │ api-gateway  │
                    │ service  │ │ :8080        │
                    │ :8084    │ │ JwtAuthFilter│
                    └──────┬───┘ └──────┬───────┘
                           │            │
   POST /auth/login ───────┘            │  هر درخواست دیگر:
   (vahid / 1234)                       │  هدر Authorization را چک می‌کند
        │                               │
        ▼                               ▼
   JWT صادر می‌شود ──► کاربر ──► با Bearer توکن می‌آید ──► امضا + انقضا تایید می‌شود
   (امضا با همان کلید)                      (اگر نباشد/خراب باشد: 401)
```

سه نکته‌ی مهم این جریان:

1. **کلید فقط یک‌بار خوانده می‌شود — در استارتاپ.** سرویس‌ها موقع بالا آمدن کلید را از Vault می‌گیرند و در حافظه نگه می‌دارند. اگر Vault بعداً پایین بیاید، سرویس‌هایی که بالا هستند به کارشان ادامه می‌دهند (چون کلید را دارند)، ولی سرویس جدید نمی‌تواند بالا بیاید.
2. **امضا با یک کلید، تایید با همان کلید.** auth-service و گیت‌وی هر دو همان یک راز (`secret/jwt`) را می‌خوانند، پس کلیدشان همیشه یکی است. اگر کلیدها فرق داشتند، توکن‌های auth-service در گیت‌وی رد می‌شدند.
3. **توکن خودش حامل اطلاعات است.** JWT سه بخش دارد (`header.payload.signature`) که با نقطه جدا می‌شوند. بخش وسط (payload) فقط Base64 است و هر کس می‌تواند بخواندش — پس هیچ‌وقت رمز یا اطلاعات حساس را در توکن نگذار. امنیت توکن از **امضا** می‌آید، نه از پنهان بودن payload: اگر کسی یک حرف توکن را عوض کند، امضا دیگر نمی‌خواند و گیت‌وی ردش می‌کند.

---

## ۳) توکن ما چه شکلی است؟

لاگین که می‌کنی، یک رشته‌ی شبیه این برمی‌گردد (بخش امضا را کوتاه کردم):

```
eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ2YWhpZCIsImlhdCI6MTc5NjA0MTkzMywiZXhwIjoxNzk2MDQ1NTMzfQ.oYCrz7KolR2kEZ...
```

سه بخش، با نقطه جدا شده:

| بخش | معنی | مثال |
|-----|------|------|
| header | الگوریتم امضا | `{"alg":"HS256"}` — یعنی HMAC با SHA-256 و کلید متقارن |
| payload | ادعاها (claims) | `{"sub":"vahid","iat":1796041933,"exp":1796045533}` |
| signature | امضای دو بخش قبلی با کلید Vault | — |

- `sub` یعنی «این توکن مال کیست» (subject = نام کاربری).
- `iat` یعنی «کی صادر شد» (issued at — به‌صورت ثانیه از ۱۹۷۰).
- `exp` یعنی «تا کی معتبر است» — `exp - iat = 3600` یعنی **۱ ساعت**. بعد از آن گیت‌وی توکن را رد می‌کند و باید دوباره لاگین کنی.

**HS256 یعنی چه؟** HMAC با SHA-256 و یک کلید **متقارن** — یعنی همان کلید هم امضا می‌کند هم تایید می‌کند (برعکس RSA که کلید خصوصی امضا می‌کند و کلید عمومی تایید). برای آموزش ساده‌تر است؛ در سیستم واقعی بزرگ معمولاً RSA می‌گذارند تا سرویس‌ها فقط کلید عمومی را داشته باشند و نتوانند خودشان توکن بسازند.

---

## ۴) کد را خط به خط ببینیم

### ۴-۱) `application.yml` — فقط آدرس Vault، نه خود کلید

هر دو سرویس (auth-service و gateway) همین دو بخش را دارند:

```yaml
spring:
  cloud:
    vault:
      # آدرس Vault (حالت dev) — فقط آدرس است، نه راز
      uri: http://localhost:8200
      authentication: TOKEN
      token: root
  config:
    import: vault://secret/jwt
```

- `spring.cloud.vault.uri` یعنی «Vault کجاست». `authentication: TOKEN` + `token: root` یعنی «با این توکن به Vault وصل شو». در حالت dev توکن root پیش‌فرض `root` است. در محیط واقعی اینجا AppRole یا Kubernetes Auth می‌آید — توکن ثابت در فایل، در تولید اشتباه است (خودش یک راز است!).
- `spring.config.import: vault://secret/jwt` یعنی «راز مسیر `secret/jwt` را از Vault بخوان و محتوایش را به‌صورت Property در دسترس بگذار». بعد از این خط، مقدار `signing-key` از دل آن راز با `${signing-key}` خوانده می‌شود.
- **دقت کن: خود کلید اینجا نیست.** اگر کلید را اینجا می‌نوشتیم، کل Vault بی‌معنی می‌شد — همان اشتباهی که Vault برای حلش ساخته شده. در `application.yml` فقط «آدرس گاوصندوق» و «شماره‌ی کشو» نوشته شده، نه «محتوای کشو».

### ۴-۲) `security/JwtKeyProvider.java` — خواندن کلید از Vault (در هر دو سرویس یکی است)

```java
@Component
public class JwtKeyProvider {

    private final String signingKeyBase64;
    private SecretKey secretKey;

    public JwtKeyProvider(@Value("${signing-key}") String signingKeyBase64) {
        this.signingKeyBase64 = signingKeyBase64;
    }

    @PostConstruct
    public void init() {
        byte[] keyBytes = Decoders.BASE64.decode(signingKeyBase64);
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        log.info("کلید امضای JWT از Vault خوانده شد (طول کلید: {} بیت)", keyBytes.length * 8);
    }

    public SecretKey secretKey() {
        return secretKey;
    }
}
```

- `@Value("${signing-key}")` یعنی «مقدار این Property را تزریق کن». این Property از Vault آمده (بخش ۴-۱). اگر Vault بالا نباشد یا راز را نداشته باشد، برنامه در استارتاپ با خطای «placeholder حل نشد» می‌ایستد — **fail fast**: بهتر از اینکه وسط کار با 500 بفهمیم کلید نیست.
- `Decoders.BASE64.decode(...)` — کلید در Vault به‌صورت Base64 ذخیره شده (چون Vault فقط متن ذخیره می‌کند)؛ اول decode می‌کنیم تا بایت‌های واقعی کلید به دست بیاید.
- `Keys.hmacShaKeyFor(keyBytes)` — از بایت‌ها یک کلید HS256 می‌سازد. اگر کلید کوتاه‌تر از ۲۵۶ بیت باشد، `WeakKeyException` می‌دهد — یعنی کلید ضعیف در استارتاپ لو می‌رود، نه وسط امضای توکن.
- لاگ فقط **طول** کلید را چاپ می‌کند (۲۵۶ بیت) — هرگز خود کلید را لاگ نکن! لاگ‌ها جاهای زیادی می‌روند و کلید در لاگ یعنی کلید لو رفته.
- این کلاس در auth-service و gateway **عمداً کپی** شده (قانون پروژه: سرویس‌ها کد مشترک ندارند). اگر کلید در دو جا فرق کند توکن‌ها رد می‌شوند — ولی چون هر دو از همان یک راز می‌خوانند، همیشه یکی‌اند.

### ۴-۳) `security/JwtService.java` — فقط امضا می‌کند (auth-service)

```java
@Component
public class JwtService {

    private final JwtKeyProvider keys;

    public JwtService(JwtKeyProvider keys) {
        this.keys = keys;
    }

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
```

- `Jwts.builder()` — سازنده‌ی توکن از کتابخانه‌ی JJWT. `subject` نام کاربری است، `issuedAt` حالا، `expiration` یک ساعت بعد.
- `signWith(keys.secretKey())` — با همان کلید Vault امضا می‌کند. `.compact()` سه بخش را با نقطه به هم می‌چسباند و رشته‌ی نهایی را می‌سازد.
- این سرویس فقط **امضا** می‌کند؛ اعتبارسنجی توکن کار گیت‌وی است. هر سرویس یک کار می‌کند — Single Responsibility.

### ۴-۴) `controller/AuthController.java` — لاگین و کاربر دمو

```java
@RestController
public class AuthController {

    // کاربر دمو — هرگز یک رمز واقعی را اینجا ننویس
    private static final String DEMO_USERNAME = "vahid";
    private static final String DEMO_PASSWORD = "1234";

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
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "نام کاربری یا رمز اشتباه است"));
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
```

- کاربر **دموی ثابت** است — فقط برای آموزش! در سیستم واقعی کاربر و رمز از دیتابیس/سرویس کاربر می‌آید و رمز **هش‌شده** مقایسه می‌شود، نه متن ساده. رمز `1234` در کد، برای دمو قابل قبول است؛ در تولید فاجعه است.
- اگر رمز اشتباه باشد، عمداً نمی‌گوییم «نام کاربری اشتباه است» یا «رمز اشتباه است» — فقط «نام کاربری یا رمز اشتباه است». اگر بگوییم کدام‌یک اشتباه است، مهاجم می‌فهمد آن نام کاربری وجود دارد.
- `LoginRequest` و `LoginResponse` دو `record` ساده‌اند (ورودی: username/password — خروجی: token).

### ۴-۵) `security/JwtAuthFilter.java` — نگهبان گیت‌وی

```java
@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private final JwtKeyProvider keys;

    public JwtAuthFilter(JwtKeyProvider keys) {
        this.keys = keys;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();

        // لاگین عمومی است — برای گرفتن توکن نباید توکن داشته باشی!
        if (path.startsWith("/auth/") || path.equals("/auth")) {
            return chain.filter(exchange);
        }

        String auth = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (auth == null || !auth.startsWith("Bearer ")) {
            return unauthorized(exchange, "توکن نیست — اول لاگین کن");
        }

        String token = auth.substring(7);
        try {
            Jwts.parser().verifyWith(keys.secretKey()).build().parseSignedClaims(token);
        } catch (JwtException | IllegalArgumentException e) {
            return unauthorized(exchange, "توکن نامعتبر یا منقضی است");
        }

        return chain.filter(exchange);
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"error\":\"Unauthorized\",\"message\":\"" + message + "\"}";
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(bytes)));
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
```

- `GlobalFilter` یعنی روی **همه‌ی** مسیرها اجرا می‌شود — نه فقط یک روت. `getOrder() = -1` یعنی قبل از مسیریابی اجرا شود، تا درخواست بی‌توکن اصلاً به سرویس نرسد.
- **لاگین را رد می‌کند:** اگر مسیر با `/auth/` شروع شود، بدون هیچ چکی درخواست را عبور می‌دهد. وگرنه برای گرفتن توکن باید توکن داشته باشی — یک دور باطل!
- **هدر را می‌خواند:** توکن در هدر `Authorization: Bearer <token>` می‌آید. `Bearer ` یعنی «حامل این توکن هستم» — قرارداد استاندارد HTTP برای توکن. اگر هدر نباشد یا با `Bearer ` شروع نشود → 401 «توکن نیست».
- **`parseSignedClaims(token)` سه چیز را یک‌جا چک می‌کند:** (۱) امضا با کلید Vault می‌خواند؟ (۲) توکن منقضی نشده؟ (۳) ساختار توکن سالم است؟ هر سه خرابی `JwtException` می‌دهند — پس یک `catch` برای هر سه کافی است. اگر سالم بود، درخواست عبور می‌کند.
- **401 با بدنه‌ی JSON:** به‌جای صفحه‌ی خطای HTML پیش‌فرض، خودمان یک JSON کوچک می‌سازیم (`{"error":"Unauthorized","message":"..."}`) تا کلاینت (Angular آینده) راحت آن را بخواند.
- نکته‌ی ریز: این فیلتر **واکنشی (reactive)** است — گیت‌وی WebFlux است و `Mono<Void>` برمی‌گرداند. خودِ اعتبارسنجی JJWT هم‌زمان (blocking) است، ولی رمزنگاری HMAC چند میکروثانیه طول می‌کشد؛ برای آموزش قابل قبول است. در تولیدِ پرترافیک، اعتبارسنجی را به یک Thread جدا می‌برند.

### ۴-۶) `pom.xml` ها — دو وابستگی جدید

```xml
<!-- Vault: خواندن کلید از Vault در استارتاپ (نسخه از BOM کلود می‌آید: 4.2.0) -->
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-vault-config</artifactId>
</dependency>
<!-- JJWT: ساختن/خواندن توکن — نسخه را خودمان در pom پدر پین کردیم (0.12.6) -->
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>
    <scope>runtime</scope>
</dependency>
```

- چرا JJWT سه تکه است؟ `jjwt-api` فقط رابط‌هاست (کدی که تو صدا می‌زنی)، `jjwt-impl` پیاده‌سازی است، `jjwt-jackson` JSON را با Jackson می‌خواند/می‌نویسد. دو تای آخر `runtime` هستند — یعنی موقع کامپایل لازم نیستند، موقع اجرا لازم‌اند.
- چرا نسخه‌ی JJWT را خودمان پین کردیم؟ چون Spring Boot نسخه‌ی JJWT را مدیریت **نمی‌کند** — در BOM بوت نیست. پس در pom پدر یک property گذاشتیم: `<jjwt.version>0.12.6</jjwt.version>` و هر دو ماژول از همان استفاده می‌کنند.
- نسخه‌ی Vault (4.2.0) از BOM کلود می‌آید — لازم نیست بنویسیمش.

### ۴-۷) `scripts/seed-vault.sh` — ساخت کلید و ذخیره در Vault

```bash
KEY=$(openssl rand -base64 32)
curl -s -X PUT -H "X-Vault-Token: $VAULT_TOKEN" \
  -d "{\"data\":{\"signing-key\":\"$KEY\"}}" \
  "$VAULT_ADDR/v1/secret/data/jwt" > /dev/null
```

- `openssl rand -base64 32` یعنی ۳۲ بایت تصادفی (۲۵۶ بیت) به‌صورت Base64 — همان چیزی که HS256 لازم دارد.
- `PUT /v1/secret/data/jwt` — این مسیر KV نسخه ۲ است. دقت کن: `data` دو بار آمده — یک بار در URL (`/data/jwt`) و یک بار در بدنه (`{"data": {...}}`). اولی یعنی «در نسخه‌ی ۲ بنویس»، دومی یعنی «این داده‌هاست». اگر `data` را در URL یادت برود، Vault خطای 404 می‌دهد.
- اگر اسکریپت را دوباره اجرا کنی، کلید **تازه** می‌شود و توکن‌های قبلی باطل می‌شوند — پس بعد از seed دوباره، سرویس‌ها را ری‌استارت کن (چون کلید را فقط در استارتاپ می‌خوانند).

---

## ۵) اجرا — ترتیب مهم است

```
Vault → (seed کلید) → RabbitMQ → Eureka → Gateway → service-1/2/3 → auth-service
```

Vault **اول** باید بالا باشد، چون auth-service و gateway کلید را در استارتاپ از Vault می‌خوانند. اگر Vault پایین باشد، هر دو در استارتاپ می‌ایستند.

**روی کامپیوتر خودت (Docker):**

```bash
docker run -d --name vault -p 8200:8200 -e VAULT_DEV_ROOT_TOKEN_ID=root hashicorp/vault server -dev -dev-listen-address=0.0.0.0:8200
bash scripts/seed-vault.sh
```

**در این ماشین (Podman — چون Docker CLI نیست):**

```bash
podman run -d --name vault --network=host -e VAULT_DEV_ROOT_TOKEN_ID=root hashicorp/vault server -dev -dev-listen-address=0.0.0.0:8200
bash scripts/seed-vault.sh
```

- با `--network=host` پورت 8200 مستقیم روی لوکال‌هاست است و `-p` لازم نیست. با Docker باید `-p 8200:8200` بزنی.
- پنل Vault: `http://localhost:8200/ui` — با توکن `root` وارد شو و مسیر `secret/jwt` را ببین (کلید آنجاست).

بعد بقیه را مثل درس‌های قبل بالا بیاور (هر کدام یک ترمینال جدا): Eureka، بعد Gateway، بعد service-1 و service-2 و service-3، بعد auth-service. هر کدام `mvn spring-boot:run` در پوشه‌ی خودش.

**یک نکته‌ی زمانی:** استارتاپ این بار کندتر است — گیت‌وی ۷۲ ثانیه و auth-service حدود ۴۹ ثانیه طول کشید (خواندن راز از Vault + ثبت در Eureka). اگر بلافاصله بعد از بالا آمدن تست بزنی، گیت‌وی `503 No servers available` می‌دهد — همان تاخیر کش درس ۳ است؛ حدود ۴۰ ثانیه صبر کن و دوباره بزن.

---

## ۶) تست واقعی — هر پنج مسیر، با دستور و خروجی دقیق

همه‌ی تست‌ها از **Gateway** انجام شد (نه مستقیم)، با Vault و RabbitMQ و هر ۶ سرویس بالا.

### مسیر (الف) — لاگین: توکن را بگیر

```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"vahid","password":"1234"}'
```

```json
{"token":"eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ2YWhpZCIsImlhdCI6MTc5NjA0MTkzMywiZXhwIjoxNzk2MDQ1NTMzfQ.oYCrz7KolR2kEZ_WrcHOcHflqh8o06_1G47Forcm6LM"}
```

بخش وسط توکن (payload) را که Base64-decode کنیم:

```json
{"sub":"vahid","iat":1796041933,"exp":1796045533}
```

- `sub=vahid` (مال کیست)، `exp - iat = 3600` ثانیه = **۱ ساعت اعتبار**.

### مسیر (ب) — با توکن: 200

```bash
curl http://localhost:8080/service-1/messages -H "Authorization: Bearer <TOKEN>"
```

```
[]
HTTP 200
```

- پیام‌ها خالی‌اند (هنوز پیامی نساخته‌ایم) ولی **200** گرفتیم — یعنی فیلتر توکن را قبول کرد و درخواست به سرویس ۱ رسید.

### مسیر (ج) — بدون توکن: 401

```bash
curl http://localhost:8080/service-1/messages
```

```json
{"error":"Unauthorized","message":"توکن نیست — اول لاگین کن"}
HTTP 401
```

### مسیر (د) — توکن دست‌کاری‌شده: 401

```bash
# فقط حرف آخر توکن را به x عوض کردیم — امضا دیگر نمی‌خواند
curl http://localhost:8080/service-1/messages -H "Authorization: Bearer <TOKEN>x"
```

```json
{"error":"Unauthorized","message":"توکن نامعتبر یا منقضی است"}
HTTP 401
```

- فقط **یک حرف** عوض شد و امضا خراب شد. همین است که JWT را امن می‌کند: توکن را نمی‌شود دست‌کاری کرد.

### مسیر (هـ) — گزارش با توکن: 200

```bash
curl http://localhost:8080/service-3/report -H "Authorization: Bearer <TOKEN>"
```

```json
{"totalMessages":0,"totalWords":0,"averageWords":0.0,"processedMessages":0,"failedMessages":0,"inSync":true,"messages":[]}
HTTP 200
```

### تست‌های اضافه — که مسیر نوشتن و ساگا هم سالم مانده‌اند

```bash
# رمز اشتباه: 401 از خود auth-service (نه از فیلتر)
curl -X POST http://localhost:8080/auth/login -H "Content-Type: application/json" -d '{"username":"vahid","password":"wrong"}'
```
```json
{"error":"نام کاربری یا رمز اشتباه است"}
HTTP 401
```

```bash
# ساخت پیام با توکن: 200 — مسیر نوشتن هم با توکن کار می‌کند
curl -X POST http://localhost:8080/service-1/messages -H "Authorization: Bearer <TOKEN>" -H "Content-Type: application/json" -d '{"text":"hello vault world"}'
```
```json
{"id":1,"text":"hello vault world","wordCount":3,"charCount":17,"createdAt":"2026-11-30T12:32:20.635401403","status":"CREATED"}
HTTP 200
```

بعد از ۴ ثانیه، همان پیام `PROCESSED` شد و گزارش `totalMessages=1` و `inSync=true` نشان داد — یعنی **ساگا با وجود احراز هویت سالم مانده** (رویدادهای RabbitMQ بین سرویس‌ها توکن نمی‌خواهند؛ فقط ورودی گیت‌وی چک می‌شود).

```bash
# ساخت پیام بدون توکن: 401 — پیام ساخته نشد
curl -X POST http://localhost:8080/service-1/messages -H "Content-Type: application/json" -d '{"text":"should not be created"}'
```
```json
{"error":"Unauthorized","message":"توکن نیست — اول لاگین کن"}
HTTP 401
```

### لاگ‌ها هم خواندن کلید از Vault را تایید می‌کنند

هر دو سرویس در استارتاپ این را لاگ کردند:

```
کلید امضای JWT از Vault خوانده شد (طول کلید: 256 بیت)
```

و Eureka هر ۵ سرویس را نشان داد: `API-GATEWAY`، `AUTH-SERVICE`، `SERVICE-1`، `SERVICE-2`، `SERVICE-3`.

---

## ۷) نکته‌هایی که باید صادقانه بدانی

1. **فقط گیت‌وی توکن را چک می‌کند.** سرویس‌های ۱ و ۲ و ۳ خودشان هیچ اعتبارسنجی نمی‌کنند — اگر کسی مستقیم به پورت 8081 بزند، بدون توکن هم جواب می‌گیرد (تست کردیم: `curl http://localhost:8081/messages` مستقیم 200 می‌دهد). در محیط واقعی هر سرویس هم باید خودش توکن را چک کند (با همان کلید Vault یا با فرستادن توکن به auth-service)؛ اینجا گیت‌وی وسیله‌ی آموزش است، نه دیوار نهایی.

2. **Vault حالت dev است — برای تولید نیست.** داده‌ها در حافظه‌اند؛ با ری‌استارت Vault کلید پاک می‌شود و باید `scripts/seed-vault.sh` را دوباره اجرا کنی و سرویس‌ها را ری‌استارت کنی. در محیط واقعی Vault با ذخیره‌ی دائمی (Raft/Consul)، TLS، و احراز هویت AppRole یا Kubernetes بالا می‌آید، نه dev. توکن `root` در dev یک میان‌بر آموزشی است.

3. **توکن root در فایل تنظیمات است.** در `application.yml` نوشته `token: root` — خودش یک راز است که در فایل است! در dev قابل قبول است (چون Vault هم dev است و توکن root پیش‌فرض همه‌جا همین است)، ولی در تولید توکن را از متغیر محیطی یا AppRole می‌گیرند، نه از فایل.

4. **کاربر دمو هاردکد است.** `vahid / 1234` در کد نوشته شده و رمز متن ساده است. فقط برای آموزش! در سیستم واقعی کاربر از دیتابیس می‌آید و رمز با BCrypt هش‌شده مقایسه می‌شود.

5. **توکن ۱ ساعت اعتبار دارد و راه باطل‌کردن ندارد.** اگر توکن لو برود، تا یک ساعت معتبر است — هیچ لیست سیاهی (blacklist) نیست. راه باطل کردن فوری، عوض کردن کلید در Vault و ری‌استارت سرویس‌هاست (که همه‌ی توکن‌ها را باطل می‌کند). در سیستم واقعی برای این کار refresh token یا blacklist در Redis می‌گذارند.

6. **کلید فقط در استارتاپ خوانده می‌شود.** اگر کلید را در Vault عوض کنی (چرخش کلید)، سرویس‌های در حال اجرا هنوز کلید قبلی را دارند و توکن‌های جدید را رد می‌کنند؛ باید سرویس‌ها را ری‌استارت کنی تا کلید تازه را بخوانند. در سیستم واقعی، کلید را دوره‌ای دوباره می‌خوانند یا سرویس را graceful ری‌استارت می‌کنند.

7. **اولین لاگین از گیت‌وی 503 داد (موقتی).** درست بعد از بالا آمدن، `/auth/login` از گیت‌وی `503 Service Unavailable` داد — چون کش LoadBalancer گیت‌وی هنوز AUTH-SERVICE را ندیده بود. بعد از حدود ۴۵ ثانیه درست شد. همان تاخیر کش درس ۳ و ۴ است؛ اگر دیدی، صبر کن و دوباره بزن.

8. **اعتبارسنجی در فیلتر هم‌زمان (blocking) است.** گیت‌وی واکنشی (WebFlux) است ولی `parseSignedClaims` هم‌زمان اجرا می‌شود. رمزنگاری HMAC چند میکروثانیه است و برای آموزش مشکلی نیست؛ در تولید پرترافیک آن را به یک Thread جدا می‌برند تا حلقه‌ی رویداد Netty قفل نشود.

---

## ۸) فایل‌های این درس — چه اضافه شد، چه عوض شد

**جدید — `auth-service/` (ماژول جدید، پورت 8084):**
- `pom.xml` — web + eureka-client + vault-config + jjwt (سه تکه) + test.
- `AuthServiceApplication.java` — `@EnableDiscoveryClient`.
- `security/JwtKeyProvider.java` — خواندن `signing-key` از Vault و ساختن کلید HS256.
- `security/JwtService.java` — ساختن توکن (subject + iat + exp یک ساعت بعد).
- `controller/AuthController.java` — `POST /login` (کاربر دمو) + `GET /health`.
- `src/main/resources/application.yml` — پورت 8084 + Vault + `config.import: vault://secret/jwt` + Eureka.

**جدید — گیت‌وی:**
- `security/JwtKeyProvider.java` — کپی همان کلاس auth-service (قانون پروژه: کد مشترک نیست).
- `security/JwtAuthFilter.java` — فیلتر سراسری: `/auth` عمومی، بقیه با `Bearer` چک می‌شوند، خراب → 401 با JSON.

**جدید — بقیه:**
- `scripts/seed-vault.sh` — ساخت کلید تصادفی ۲۵۶ بیتی و ذخیره در `secret/jwt`.
- `docs/lesson-05-vault-jwt-fa.md` — همین درس.

**تغییر:**
- `pom.xml` (پدر) — ماژول `auth-service` + property `jjwt.version=0.12.6` + مدیریت نسخه‌ی سه تکه‌ی JJWT.
- `api-gateway/pom.xml` — vault-config + jjwt (سه تکه).
- `api-gateway/src/main/resources/application.yml` — Vault + `config.import` + روت `auth-service` (`lb://auth-service`، مسیر `/auth/**`).
- `README.md` — جدول ماژول‌ها + ترتیب اجرا (Vault اول) + بخش «Vault + JWT».

**Gateway و سرویس‌های ۱ تا ۳:** منطق پیام‌ها و ساگا دست نخورده — فقط گیت‌وی حالا جلوی در نگهبان دارد.

---

## ۹) قدم بعد

احراز هویت کامل شد: لاگین توکن می‌دهد، گیت‌وی توکن را می‌شناسد، کلید در Vault است و در هیچ فایلی نیست. قدم بعدی طبق نقشه، **رابط Angular** است — یک صفحه‌ی لاگین و نمایش پیام‌ها و گزارش که توکن را در هدر می‌فرستد. بعد از آن Kubernetes (استقرار نهایی).

---

*ساخته و تست شده و پوش شده در ۲۰۲۶-۱۲-۰۱ (کامیت 6bb5fc1) — روی گیت‌هاب است.*
