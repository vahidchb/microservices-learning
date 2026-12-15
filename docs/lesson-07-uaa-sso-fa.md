# درس ۷ — UAA و SSO: لاگین مرکزی استاندارد با OAuth2 و OpenID Connect

> **وضعیت: ساخته و تست شده به‌صورت محلی — هنوز به گیت‌هاب پوش نشده است. منتظر کلمه‌ی توست («پوش کن»).**

> این درس را بعد از درس ۶ بخوان. در درس ۵ لاگین را خودمان ساخته بودیم (`POST /login` + کلید مشترک) تا پایه‌ی JWT را بفهمی؛ حالا همان لاگین را استاندارد می‌کنیم، همان‌طور که در محیط‌های واقعی (و سامانه‌ی خودتان) هست: یک **UAA** مرکزی، یک صفحه‌ی لاگین برای همه، و هر سه سرویس فقط توکنش را قبول می‌کنند.

---

## ۱) چرا لاگین باید در UAA باشد؟

تا درس ۶ وضعیت این بود:

- فرم لاگین داخل Angular بود و رمز کاربر به دست Angular می‌رسید.
- `auth-service` با یک `POST /login` ساده توکن می‌ساخت — قراردادی که خودمان اختراع کرده بودیم.
- فقط گیت‌وی توکن را چک می‌کرد؛ اگر کسی مستقیم به پورت 8081 می‌زد، بدون توکن هم جواب می‌گرفت.
- کلید امضا مشترک بود (HS256): هرکس می‌خواست امضا را چک کند، باید همان راز را از Vault می‌خواند.

در یک سیستم واقعی هیچ‌کدام از این‌ها استاندارد نیست. استاندارد امروز این است:

| نقش | کیست؟ | کارش |
|---|---|---|
| **UAA** (Authorization Server) | همان `auth-service` ما، حالا با نام `uaa` در Eureka | تنها صفحه‌ی لاگین، چک‌کردن رمز، صدور توکن |
| **کلاینت** (Client) | Angular (`angular-app`) | کاربر را برای لاگین به UAA می‌فرستد، کد را با توکن عوض می‌کند |
| **Resource Server** | گیت‌وی + هر سه سرویس | صفحه‌ی لاگین ندارند؛ فقط توکن UAA را چک می‌کنند |
| **کاربر** (Resource Owner) | وحید | فقط روی صفحه‌ی UAA رمز می‌زند |

به این می‌گویند **SSO** (Single Sign-On): یک بار در UAA لاگین می‌کنی و هر سه سرویس تو را می‌شناسند، چون هر سه به یک UAA اعتماد دارند و توکنش را قبول می‌کنند. اگر فردا یک برنامه‌ی دوم هم اضافه شود، او هم کاربر را به همان صفحه‌ی لاگین می‌فرستد و چون نشست UAA هنوز زنده است، دیگر رمز نمی‌پرسد.

دو استاندارد روی هم سوارند:

- **OAuth2** — «اجازه‌ی دسترسی»: برنامه (Angular) از طرف کاربر، توکن دسترسی (access_token) می‌گیرد و با آن API صدا می‌زند.
- **OpenID Connect (OIDC)** — لایه‌ی «لاگین» روی OAuth2: علاوه بر access_token یک **id_token** هم می‌دهد که کارت شناسایی کاربر است (اسمش، شناسه‌اش) تا Angular بداند چه کسی وارد شده.

قیاس: UAA مثل دفتر حراست یک مجتمع است. یک بار آنجا کارتت را نشان می‌دهی و یک کارت عبور می‌گیری؛ هر ساختمان (سرویس) فقط کارت را چک می‌کند و خودش دفتر حراست ندارد. رمزت را هم فقط به حراست می‌دهی، نه به هر ساختمان.

---

## ۲) جریان لاگین، قدم‌به‌قدم

```
 مرورگر (Angular :4200)              UAA (:8084)                 گیت‌وی/سرویس‌ها
        │                                │                              │
  ۱) دکمه‌ی «ورود با SSO»                │                              │
        │  ساخت PKCE: verifier (راز)     │                              │
        │  و challenge = SHA256(verifier)│                              │
        │                                │                              │
  ۲) redirect به /oauth2/authorize ─────►│                              │
        │   ?client_id=angular-app       │  لاگین نیست؟                 │
        │   &redirect_uri=.../callback   │  ──► صفحه‌ی لاگین UAA        │
        │   &scope=openid profile        │  کاربر رمز می‌زند (فقط اینجا)│
        │   &code_challenge=...          │  رمز با BCrypt چک می‌شود     │
        │                                │                              │
  ۳) redirect برگشت به /callback ◄───────│                              │
        │   ?code=کد-یک‌بارمصرف&state=... │                              │
        │                                │                              │
  ۴) POST /oauth2/token ────────────────►│                              │
        │   code + code_verifier (راز)   │  هش راز = challenge؟ ✓       │
        │◄── access_token + id_token ────│                              │
        │                                │                              │
  ۵) GET /service-1/messages ─────────────────────────────────────────►│
        │   Authorization: Bearer <access_token>                       │
        │                                │   امضا با کلید عمومی JWKS ✓  │
        │◄──────────────────────────────────────────── جواب پیام‌ها ────│
```

چند نکته‌ی کلیدی این جریان:

1. **رمز هرگز به Angular نمی‌رسد.** Angular فقط مرورگر را به UAA می‌فرستد؛ فرم لاگین و چک‌کردن رمز روی UAA است. برای همین اگر یک برنامه‌ی جعلی صفحه‌ی لاگین شبیه بسازد، کاربر باید به آدرس UAA شک کند — عادت استاندارد همین است: رمز فقط روی دامنه‌ی SSO.
2. **کد (code) یک‌بارمصرف و کوتاه‌عمر است** و به‌تنهایی به درد نمی‌خورد؛ برای تبدیلش به توکن، راز PKCE هم لازم است (قدم ۴).
3. **PKCE** (خوانده می‌شود «پیکسی»): Angular یک راز تصادفی (`code_verifier`) می‌سازد و فقط هش آن (`code_challenge`) را در قدم ۲ می‌فرستد. موقع گرفتن توکن، خود راز را نشان می‌دهد و UAA هشش را با challenge مقایسه می‌کند. اگر کسی کد را وسط راه بدزدد، بدون راز نمی‌تواند توکن بگیرد. کلاینت Angular «عمومی» است (راز کلاینت ندارد، چون کدش در مرورگر همه هست) و PKCE جبرانش می‌کند — امروز برای همه‌ی کلاینت‌ها توصیه می‌شود.
4. **state** یک مقدار تصادفی دیگر است که Angular موقع برگشت چکش می‌کند تا مطمئن شود این برگشت، جواب همان درخواستی است که خودش فرستاده (ضد CSRF).
5. **دو توکن، دو کار:** `access_token` برای صدا زدن APIهاست و گیت‌وی و سرویس‌ها چکش می‌کنند. `id_token` برای خود Angular است تا بداند چه کسی وارد شده (اسم بالای داشبورد از آن می‌آید). این دو را قاطی نکن: id_token را نباید به API فرستاد.

---

## ۳) کلید امضا: از HS256 مشترک تا RS256 نامتقارن

در درس ۵ کلید یک راز مشترک بود (HS256): UAA با آن امضا می‌کرد و گیت‌وی با همان راز امضا را چک می‌کرد — پس گیت‌وی هم باید به Vault وصل می‌شد و راز در دو جا بود.

حالا امضا **RS256** است: یک جفت کلید RSA.

- **کلید خصوصی** فقط در Vault است (مسیر `secret/uaa`) و فقط UAA در استارتاپ می‌خواندش. فقط UAA می‌تواند توکن امضا کند.
- **کلید عمومی** را UAA در آدرس `http://localhost:8084/oauth2/jwks` منتشر می‌کند (JWKS یعنی مجموعه‌ی کلیدهای عمومی به قالب JSON). گیت‌وی و هر سه سرویس از آنجا کلید عمومی را می‌گیرند و امضا را چک می‌کنند — بدون هیچ رازی و بدون اتصال به Vault.

هر توکن در سربرگش یک `kid` دارد (شناسه‌ی کلید) تا چک‌کننده بداند از JWKS کدام کلید را بردارد؛ وقتی کلید عوض شود (seed دوباره)، kid هم عوض می‌شود و توکن‌های قبلی دیگر قبول نمی‌شوند.

و **issuer** یعنی «صادرکننده»: داخل هر توکن نوشته شده `iss: http://localhost:8084`. سرویس‌ها فقط توکنی را قبول می‌کنند که iss آن دقیقاً همین باشد و امضایش با کلید عمومی همین UAA جور دربیاید. سند **discovery** در `/.well-known/openid-configuration` نقشه‌ی همه‌ی آدرس‌های UAA است (authorize کجاست، token کجاست، JWKS کجاست) تا هیچ‌کس لازم نباشد این آدرس‌ها را هاردکد کند — فقط آدرس issuer را می‌دانند و بقیه را از آن می‌خوانند.

برای همین آدرس UAA ثابت و مستقیم است و لاگین از گیت‌وی نمی‌گذرد: مرورگر باید صفحه‌ی لاگین UAA را ببیند و issuer باید یک آدرس پایدار باشد (در محیط واقعی مثل `https://sso.example.com`). بقیه‌ی سرویس‌ها مثل قبل خودشان را در Eureka ثبت می‌کنند و گیت‌وی با `lb://service-1` پیدایشان می‌کند — هیچ IP ثابتی در کد نیست. UAA هم در Eureka ثبت می‌شود (با نام `uaa`)، ولی آدرس issuer آن را از رجیستری نمی‌گیریم.

---

## ۴) کد را خط به خط ببینیم

### ۴-۱) `auth-service` حالا UAA است

پوشه هنوز `auth-service` است (تا تاریخچه‌ی گیت به‌هم نریزد) ولی در Eureka با نام `uaa` ثبت می‌شود. در `pom.xml` سه استارتر تازه آمده:

- `spring-boot-starter-oauth2-authorization-server` — خود Authorization Server استاندارد؛ همه‌ی endpointها (`/oauth2/authorize`، `/oauth2/token`، `/oauth2/jwks`، discovery، userinfo، خروج) از این می‌آیند و ما پیاده‌شان نکرده‌ایم.
- `spring-boot-starter-security` — فرم لاگین و BCrypt.
- `spring-boot-starter-thymeleaf` — صفحه‌ی لاگین فارسی خودمان.

و JJWT حذف شده؛ ساختن و امضای توکن دیگر کار خود اسپرینگ است.

### ۴-۲) `config/AuthorizationServerConfig.java` — قلب UAA

مهم‌ترین فایل این درس. دو زنجیره‌ی امنیتی دارد و ترتیبشان مهم است:

- **زنجیره‌ی ۱** (`@Order(HIGHEST_PRECEDENCE)`) فقط روی مسیرهای Authorization Server اجرا می‌شود. خط `oidc(Customizer.withDefaults())` یعنی OpenID Connect روشن باشد. خط `authenticationEntryPoint(new LoginUrlAuthenticationEntryPoint("/login"))` یعنی کاربر لاگین‌نکرده را به صفحه‌ی لاگین بفرست، نه اینکه خطای خشک بدهی — لحظه‌ی SSO همین‌جاست.
- **زنجیره‌ی ۲** برای بقیه‌ی مسیرهاست: `/login` و `/health` عمومی‌اند و فرم لاگین همان صفحه‌ی فارسی ماست.

بقیه‌ی بین‌های (bean) این فایل:

- `registeredClientRepository` — کلاینت `angular-app`: عمومی (بدون راز)، فقط جریان Authorization Code، آدرس برگشت دقیقاً `http://localhost:4200/callback` (لیست سفید؛ آدرس دیگر رد می‌شود)، scopeهای `openid` و `profile`، PKCE اجباری (`requireProofKey(true)`)، بدون صفحه‌ی رضایت، access_token یک‌ساعته. در حافظه نگهش می‌داریم — فقط برای آموزش؛ واقعی‌اش در دیتابیس است.
- `userDetailsService` — کاربر دمو `vahid` با رمز هش‌شده‌ی BCrypt و نقش `USER`. در سیستم واقعی کاربرها از دیتابیس می‌آیند.
- `jwkSource` — کلید امضا از `JwtKeyProvider` (بخش بعد).
- `authorizationServerSettings` — آدرس issuer: `http://localhost:8084`.
- `corsConfigurationSource` — Angular از مبدأ `:4200` کد را به `/oauth2/token` می‌فرستد؛ بدون CORS مرورگر جواب را دور می‌اندازد (همان درس ۶، این بار روی UAA).

### ۴-۳) `security/JwtKeyProvider.java` — کلید خصوصی از Vault

در درس ۵ این کلاس کلید مشترک را می‌خواند؛ حالا کلید خصوصی RSA را می‌خواند:

1. مقدار `uaa-signing-key` از Vault می‌آید (`spring.config.import: vault://secret/uaa`)؛ Base64 است.
2. از بایت‌های DER (قالب PKCS8) شیء کلید خصوصی ساخته می‌شود.
3. کلید عمومی از روی همان کلید خصوصی درآورده می‌شود (در RSA هر دو عدد لازمش داخل کلید خصوصی هست) — پس لازم نیست جداگانه نگهش داریم.
4. هر دو در یک JWK گذاشته می‌شوند و `kid` از خود کلید حساب می‌شود (thumbprint).

`scripts/seed-vault.sh` هم عوض شده: با `openssl genpkey` یک کلید RSA ۲۰۴۸بیتی می‌سازد، با `openssl pkcs8` به قالب PKCS8 تبدیلش می‌کند (خروجی خام genpkey قالب سنتی PKCS#1 است و جاوا آن را با خطای `algid parse error` رد می‌کند — این را در تست واقعی دیدیم)، Base64 می‌کند و در `secret/uaa` می‌گذارد. کلید خصوصی روی دیسک نمی‌ماند (فایل موقت پاک می‌شود).

### ۴-۴) `security/JwtService.java` — ادعاهای اضافه‌ی توکن

در درس ۵ این کلاس خودش JWT می‌ساخت. حالا ساختن و امضا کار اسپرینگ است و این کلاس فقط **Token Customizer** است: ادعای `name` را به هر دو توکن و `roles` را به access_token اضافه می‌کند تا سرویس‌ها و Angular بدون پرسیدن از UAA بدانند توکن مال کیست و چه نقشی دارد. ادعاهای استاندارد (`sub`، `iss`، `exp`، `scope` و...) را خود اسپرینگ می‌گذارد.

### ۴-۵) `controller/AuthController.java` و `templates/login.html`

`POST /login` درس ۵ حذف شده. کنترلر فقط صفحه‌ی لاگین فارسی را نشان می‌دهد و `/health` دارد. خود فرم در `templates/login.html` است و یک نکته‌ی مهم دارد: `th:action` — Thymeleaf با آن توکن CSRF را خودش به فرم اضافه می‌کند؛ بدون آن اسپرینگ POST لاگین را با 403 رد می‌کند. رمز اشتباه با `?error` برمی‌گردد و پیامش عمداً نمی‌گوید نام کاربری اشتباه بود یا رمز.

### ۴-۶) گیت‌وی — Resource Server reactive

فیلتر دستی `JwtAuthFilter` و `JwtKeyProvider` گیت‌وی حذف شده‌اند. به‌جایش:

- در `pom.xml`: استارتر `spring-boot-starter-oauth2-resource-server`.
- در `application.yml`: فقط `issuer-uri: http://localhost:8084` — اسپرینگ سند discovery و JWKS را خودش پیدا می‌کند. مسیر `/auth/**` هم حذف شده، چون لاگین دیگر از گیت‌وی نمی‌گذرد.
- فایل تازه‌ی `config/SecurityConfig.java`: همه‌ی مسیرها توکن می‌خواهند، جز preflight مرورگر (`OPTIONS`) که توکن ندارد و جواب CORS را `globalcors` می‌دهد. گیت‌وی reactive است، برای همین زنجیره‌اش `ServerHttpSecurity` است.

### ۴-۷) هر سه سرویس — Resource Server

هر سرویس یک `config/SecurityConfig.java` کوچک گرفته و در `application.yml` همان `issuer-uri` را دارد. نتیجه: دسترسی مستقیم به پورت سرویس هم بدون توکن 401 می‌گیرد — راه دوری که در درس ۵ باز بود، بسته شد. سرویس‌ها صفحه‌ی لاگین ندارند و نباید هم داشته باشند؛ فقط توکن UAA را چک می‌کنند.

### ۴-۸) سرویس ۳ و Token Relay

از وقتی سرویس ۱ و ۲ هم توکن می‌خواهند، تماس سرویس ۳ به آن‌ها بدون توکن 401 می‌گیرد. راه استاندارد **Token Relay** است: توکن همان کاربری را که گزارش را خواسته، جلو می‌فرستیم. در `RestTemplateConfig` یک اینترسپتور گذاشتیم که توکن را از `SecurityContext` (همان جایی که اسپرینگ بعد از چک‌کردن توکن، هویت کاربر را می‌گذارد) برمی‌دارد و هدر `Authorization: Bearer` را به درخواست خروجی اضافه می‌کند.

### ۴-۹) Angular — بدون فرم لاگین

- `auth.service.ts` بازنویسی شده: `login()` راز PKCE و state می‌سازد و مرورگر را به UAA می‌فرستد؛ `handleCallback()` کد را با توکن عوض می‌کند و اسم کاربر را از id_token می‌خواند؛ `logout()` خروج مرکزی از UAA است (`/connect/logout` با `id_token_hint`) تا نشست UAA هم بسته شود. توکن‌ها در `sessionStorage`‌اند (با بستن تب پاک می‌شوند)، نه `localStorage` درس ۶.
- `login/` دیگر فرم ندارد؛ فقط دکمه‌ی «ورود با SSO» است.
- کامپوننت تازه‌ی `callback/` برگشت از UAA را می‌گیرد (`/callback?code=...`)، کد را عوض می‌کند و داشبورد را نشان می‌دهد.
- `auth.interceptor.ts` مثل قبل هدر Bearer را اضافه می‌کند، با یک تفاوت: درخواست‌های خود UAA را دست نمی‌زند (تبدیل کد به توکن، Bearer نمی‌خواهد).

---

## ۵) اجرا — ترتیب مهم است

UAA باید قبل از گیت‌وی و سرویس‌ها بالا بیاید، چون آن‌ها در استارتاپ سند discovery و JWKS را از UAA می‌خوانند.

```bash
# 0. Vault + ساخت کلید RSA در آن
docker run -d --name vault -p 8200:8200 -e VAULT_DEV_ROOT_TOKEN_ID=root hashicorp/vault server -dev -dev-listen-address=0.0.0.0:8200
bash scripts/seed-vault.sh

# 1. RabbitMQ
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management

# 2. رجیستری، 3. UAA، 4. گیت‌وی، 5 تا 7. سرویس‌های ۱ و ۲ و ۳
cd eureka-server && mvn spring-boot:run
cd auth-service && mvn spring-boot:run
cd api-gateway && mvn spring-boot:run
cd service-1 && mvn spring-boot:run
cd service-2 && mvn spring-boot:run
cd service-3 && mvn spring-boot:run

# 8. فرانت‌اند
cd frontend && npm install && npm start
```

بعد مرورگر: `http://localhost:4200` ← «ورود با SSO» ← صفحه‌ی لاگین UAA ← `vahid` / `1234` ← داشبورد.

---

## ۶) تست واقعی — هر مسیر، با خروجی دقیق

جریان مرورگر را با اسکریپت (کوکی + CSRF + PKCE واقعی) قدم‌به‌قدم اجرا کردیم؛
خروجی واقعی هر قدم این بود:

| قدم | نتیجه‌ی واقعی |
|---|---|
| سند discovery | `200` — issuer برابر `http://localhost:8084`، آدرس‌های authorize/token/jwks/userinfo/end_session |
| JWKS | `200` — کلید `kty=RSA` با kid، بدون بخش خصوصی (`d` ندارد) |
| authorize بدون لاگین | `302` به `http://localhost:8084/login` |
| صفحه‌ی لاگین | `200` — فارسی، با توکن CSRF در فرم |
| رمز اشتباه | `302` به `/login?error` و پیام «نام کاربری یا رمز اشتباه است» روی صفحه |
| لاگین درست (`vahid`/`1234`) | `302` برگشت به همان درخواست authorize، بعد `302` به `http://localhost:4200/callback?code=...&state=...` و state درست بود |
| تبدیل کد به توکن (PKCE) | `200` — `access_token` + `id_token`، نوع Bearer، اعتبار ۳۵۹۹ ثانیه، scope برابر `openid profile` |
| ادعاهای access_token | سربرگ `alg=RS256` با kid؛ `iss=http://localhost:8084`، `sub=vahid`، `name=vahid`، `roles=["USER"]`، عمر ۳۶۰۰ ثانیه |
| ادعاهای id_token | `sub=vahid`، `name=vahid`، `preferred_username=vahid`، `aud=angular-app` |
| userinfo با توکن | `200` — `{"sub":"vahid","name":"vahid","preferred_username":"vahid"}` |
| preflight مرورگر | روی `/oauth2/token` و روی گیت‌وی هر دو `200` با `Access-Control-Allow-Origin: http://localhost:4200` |
| بدون توکن | گیت‌وی `401`، سرویس ۱ مستقیم `401`، سرویس ۲ `401`، سرویس ۳ `401` |
| توکن دست‌کاری‌شده | گیت‌وی `401`، سرویس ۱ مستقیم `401` |
| ساخت پیام از گیت‌وی با توکن | `200` با وضعیت `CREATED`، چند ثانیه بعد `PROCESSED` شد (ساگا از راه RabbitMQ) |
| گزارش از گیت‌وی | `200` — `totalMessages=1`، `processedMessages=1`، `inSync=true` (یعنی Token Relay سرویس ۳ به ۱ و ۲ کار کرد) |
| Eureka | هر پنج سرویس ثبت‌اند: `API-GATEWAY`، `SERVICE-1`، `SERVICE-2`، `SERVICE-3`، `UAA` |
| خروج مرکزی | `302` به `http://localhost:4200/` و authorize بعدی دوباره به صفحه‌ی لاگین رفت (نشست UAA بسته شد) |

بیلدها هم هر دو پاس شدند: `mvn package` هر شش ماژول و `ng build` فرانت‌اند؛
سرور توسعه‌ی Angular هم روی `/` و `/callback` هر دو `200` داد.


---

## ۷) نکته‌هایی که باید صادقانه بدانی

- **کاربر و کلاینت در حافظه‌اند.** با ری‌استارت UAA نشست‌ها و کدها پاک می‌شوند. در سیستم واقعی هر دو در دیتابیس‌اند و رمز کاربر دمو هرگز در کد نیست.
- **refresh token نداریم.** access_token یک ساعت اعتبار دارد؛ بعدش Angular دوباره از راه UAA لاگین می‌کند (اگر نشست UAA زنده باشد، بدون رمز). در سیستم واقعی برای SPA یا refresh token چرخشی می‌گذارند یا الگوی BFF.
- **توکن در sessionStorage است** و در برابر XSS آسیب‌پذیر است؛ از localStorage بهتر است (با بستن تب پاک می‌شود) ولی راه نهایی نیست.
- **Vault حالت dev است** و issuer روی `http://localhost:8084` است؛ در محیط واقعی Vault ذخیره‌ی دائمی دارد و UAA روی HTTPS با دامنه‌ی ثابت SSO است. کوکی نشست روی HTTP محلی کار می‌کند، ولی همین تنظیم روی اینترنت ناامن است.
- **نقش‌ها هنوز فقط داخل توکن‌اند** (`roles: ["USER"]`) و هیچ سرویسی بر اساس نقش محدود نمی‌کند؛ قدم بعدی اگر خواستی، محدودکردن یک endpoint به یک نقش است.
- خروج مرکزی نشست UAA را می‌بندد، ولی access_token صادرشده تا پایان اعتبارش (یک ساعت) هنوز قبول می‌شود — خاصیت ذاتی JWT است؛ ابطال فوری یعنی لیست سیاه یا عمر کوتاه‌تر توکن.

---

## ۸) فایل‌های این درس — چه اضافه شد، چه عوض شد، چه حذف شد

**تازه:**

- `auth-service/src/main/java/com/vahid/microservices/auth/config/AuthorizationServerConfig.java` — قلب UAA
- `auth-service/src/main/resources/templates/login.html` — صفحه‌ی لاگین مرکزی فارسی
- `api-gateway/src/main/java/com/vahid/microservices/gateway/config/SecurityConfig.java` — Resource Server گیت‌وی
- `service-1/.../config/SecurityConfig.java` و همین در سرویس ۲ و ۳ — Resource Server هر سرویس
- `frontend/src/app/callback/` — صفحه‌ی برگشت از UAA (سه فایل)
- `docs/lesson-07-uaa-sso-fa.md` — همین درس

**عوض‌شده:**

- `auth-service` — pom (استارترهای Authorization Server/Security/Thymeleaf، حذف JJWT)، `application.yml` (نام `uaa`، راز `secret/uaa`)، `JwtKeyProvider` (RSA از Vault)، `JwtService` (Token Customizer)، `AuthController` (فقط صفحه‌ی لاگین و health)
- `api-gateway` — pom (Resource Server، حذف Vault و JJWT)، `application.yml` (issuer-uri، حذف مسیر `/auth/**`)
- هر سه سرویس — pom و `application.yml` (Resource Server + issuer-uri)؛ سرویس ۳: Token Relay در `RestTemplateConfig`
- `frontend` — `auth.service.ts` (جریان PKCE)، `login/` (فقط دکمه‌ی SSO)، `auth.interceptor.ts`، `app.ts`/`app.html`، `models.ts`
- `scripts/seed-vault.sh` — کلید RSA به‌جای راز مشترک
- `pom.xml` پدر — حذف JJWT
- `README.md` و سربرگ درس‌های ۵ و ۶ — اشاره به درس ۷

**حذف‌شده:**

- `api-gateway/.../security/JwtAuthFilter.java` و `JwtKeyProvider.java` — فیلتر دستی درس ۵؛ Resource Server استاندارد جایش را گرفت.

---

## ۹) قدم بعد

حالا سیستم یک لاگین مرکزی استاندارد دارد: یک صفحه برای همه، توکنی که هر سه سرویس و گیت‌وی قبولش می‌کنند، و کلید خصوصی‌ای که فقط در Vault و دست UAA است. قدم بعدی طبق نقشه **Kubernetes** است — استقرار همه‌ی این‌ها با هم؛ آنجا issuer و آدرس UAA را باید با نام سرویس و Ingress درست کنیم که خودش یک درس عملی خوب است.

---

*ساخته و تست شده به‌صورت محلی — هنوز پوش نشده؛ با «پوش کن» می‌رود روی گیت‌هاب.*
