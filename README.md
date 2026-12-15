# Microservices Learning — پروژه آموزشی میکروسرویس

پروژه‌ای آموزشی برای یادگیری عملی میکروسرویس با **Java 21** و **Spring Boot 3** و **Spring Cloud** — هدف: پذیرش در آگهی Senior Java Developer (کارگزاری مفید).

## معماری

```
                    ┌─────────────────┐      لاگین مرکزی (SSO)
                    │  Angular UI     │ ───────────────────┐
                    │  :4200          │                    ▼
                    └────────┬────────┘          ┌─────────────────┐
                             │                   │  UAA            │  :8084
                             │                   │  OAuth2 + OIDC  │
                             │                   └─────────────────┘
                    ┌────────▼────────┐
                    │  api-gateway    │  :8080
                    │  Spring Cloud   │
                    │  Gateway        │
                    └────────┬────────┘
                             │
              ┌──────────────┼──────────────┐
              │              │              │
     ┌────────▼──────┐ ┌────▼──────┐ ┌─────▼─────┐
     │  service-1    │ │ service-2 │ │ service-3 │
     │  :8081        │ │ :8082     │ │ :8083     │
     │  messages     │ │ processor │ │ report    │
     └───────┬───────┘ └─────┬─────┘ └─────┬─────┘
            │   RabbitMQ    │   REST (sync) │
            └───────────────┴───────────────┘
                    ┌─────────────────┐
                    │  eureka-server  │  :8761
                    │  Service Registry│
                    └─────────────────┘
```

- **service-1** پیام ذخیره می‌کند + محاسبه ساده (تعداد کلمه/کاراکتر) + رویداد `message.created` را به RabbitMQ می‌فرستد. هر پیام یک وضعیت دارد: `CREATED` → `PROCESSED` یا `FAILED` (ساگا — درس ۴).
- **service-2** پیام‌ها را از RabbitMQ می‌گیرد، ذخیره می‌کند و آمار می‌سازد (تعداد پیام، مجموع کلمه، میانگین کلمه). بعد از پردازش موفق، `message.processed` می‌فرستد؛ اگر متن پیام شامل `fail` باشد، پردازش را ناموفق فرض می‌کند، پیام را ذخیره نمی‌کند و `message.processing.failed` می‌فرستد (ساگا — درس ۴).
- **service-3** با REST هم‌زمان از سرویس ۱ و ۲ می‌خواند و گزارش می‌سازد (تعداد پیام، مجموع و میانگین کلمه، تعداد پردازش‌شده، تعداد ناموفق `failedMessages`، و `inSync` — آیا همه پیام‌ها به سرویس ۲ رسیده‌اند؟).
- پیام بین سرویس ۱ و ۲ با **RabbitMQ** (غیرهم‌زمان)، بقیه ارتباط‌ها **REST** (هم‌زمان).
- **UAA** مرکز لاگین است (SSO، درس ۷): صفحه‌ی لاگین فقط آنجاست و هر سه سرویس و گیت‌وی توکنش را قبول می‌کنند (Resource Server). **Vault** کلید خصوصی RSA امضای توکن را نگه می‌دارد؛ **Saga** تراکنش توزیع‌شده را مدیریت می‌کند؛ **Kubernetes** استقرار نهایی است.

## ماژول‌ها (فعلاً)

| ماژول | پورت | توضیح |
|---|---|---|
| eureka-server | 8761 | رجیستری سرویس‌ها |
| api-gateway | 8080 | ورودی API؛ مسیریابی به سرویس‌ها + چک‌کردن توکن UAA |
| service-1 | 8081 | پیام + محاسبه ساده + انتشار رویداد به RabbitMQ |
| service-2 | 8082 | گرفتن رویداد از RabbitMQ + آمار |
| service-3 | 8083 | خواندن REST از سرویس ۱ و ۲ + گزارش |
| auth-service (UAA) | 8084 | لاگین مرکزی SSO — OAuth2 + OpenID Connect (کلید خصوصی RSA از Vault می‌آید) |
| frontend (Angular) | 4200 | لیست پیام‌ها + گزارش از راه گیت‌وی؛ لاگین در UAA (فرم لاگین خودش ندارد) |
| Vault (dev) | 8200 | نگه‌داشتن کلید خصوصی RSA امضای توکن UAA — در هیچ فایل کد/yaml نیست |

## اجرا (به ترتیب)

ترتیب مهم است: UAA باید قبل از گیت‌وی و سرویس‌ها بالا بیاید، چون آن‌ها در استارتاپ
سند discovery و کلید عمومی (JWKS) را از UAA می‌خوانند.

```bash
# 0. Vault — اول از همه (کلید خصوصی RSA امضای توکن را نگه می‌دارد؛ فقط UAA آن را می‌خواند)
docker run -d --name vault -p 8200:8200 -e VAULT_DEV_ROOT_TOKEN_ID=root hashicorp/vault server -dev -dev-listen-address=0.0.0.0:8200
# ساخت کلید خصوصی RSA و ذخیره آن در Vault (مسیر secret/uaa):
bash scripts/seed-vault.sh
# پنل Vault: http://localhost:8200/ui (توکن: root)

# 1. RabbitMQ — (بدون آن POST سرویس ۱ خطا می‌دهد)
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management
# پنل مدیریت: http://localhost:15672 (guest / guest)

# 2. رجیستری
cd eureka-server && mvn spring-boot:run

# 3. UAA — مرکز لاگین (SSO)؛ قبل از گیت‌وی و سرویس‌ها
cd auth-service && mvn spring-boot:run
# سند discovery: http://localhost:8084/.well-known/openid-configuration

# 4. گیت‌وی
cd api-gateway && mvn spring-boot:run

# 5. سرویس ۱
cd service-1 && mvn spring-boot:run

# 6. سرویس ۲
cd service-2 && mvn spring-boot:run

# 7. سرویس ۳
cd service-3 && mvn spring-boot:run

# 8. فرانت‌اند
cd frontend && npm install && npm start   # http://localhost:4200
```

## تست سریع

ساده‌ترین راه: مرورگر را باز کن روی `http://localhost:4200`، دکمه‌ی «ورود با SSO»
را بزن، روی صفحه‌ی لاگین UAA با کاربر دمو وارد شو (`vahid` / `1234`) و پیام بساز.

با curl هم می‌شود جریان استاندارد را قدم‌به‌قدم دید (توضیح کامل در درس ۷):

```bash
# سند discovery و کلید عمومی UAA — عمومی‌اند، توکن نمی‌خواهند
curl http://localhost:8084/.well-known/openid-configuration
curl http://localhost:8084/oauth2/jwks

# بدون توکن: گیت‌وی و خود سرویس هر دو 401 می‌دهند
curl -i http://localhost:8080/service-1/messages
curl -i http://localhost:8081/messages

# با توکن معتبر UAA (از جریان لاگین مرورگر یا درس ۷): 200
curl http://localhost:8080/service-1/messages -H "Authorization: Bearer <TOKEN>"
curl -X POST http://localhost:8080/service-1/messages -H "Authorization: Bearer <TOKEN>" -H "Content-Type: application/json" -d '{"text":"hello sso world"}'
curl http://localhost:8080/service-3/report -H "Authorization: Bearer <TOKEN>"

# داشبورد Eureka — هر شش سرویس باید ثبت شده باشند (uaa هم هست)
http://localhost:8761
```

## ساگا (Saga) — تراکنش توزیع‌شده با رویداد (درس ۴)

تراکنش «ساختن و پردازش یک پیام» سه قدم محلی دارد: سرویس ۱ ذخیره می‌کند (`CREATED`)، سرویس ۲ پردازش می‌کند (`PROCESSED`)، سرویس ۳ گزارش می‌دهد. اگر پردازش خراب شود، سرویس ۱ پیام را `FAILED` علامت می‌زند (جبران — پیام حذف نمی‌شود).

**محرک شکست (فقط برای دمو):** اگر متن پیام شامل کلمه‌ی `fail` باشد، سرویس ۲ پردازش را ناموفق فرض می‌کند. این منطق واقعی نیست؛ در سیستم واقعی شکست یعنی یک خطای واقعی.

```bash
# مسیر موفق
curl -X POST http://localhost:8080/service-1/messages -H "Authorization: Bearer <TOKEN>" -H "Content-Type: application/json" -d '{"text":"hello saga world"}'
# چند ثانیه بعد: وضعیت پیام PROCESSED می‌شود؛ گزارش: processedMessages=1، failedMessages=0، inSync=true

# مسیر شکست
curl -X POST http://localhost:8080/service-1/messages -H "Authorization: Bearer <TOKEN>" -H "Content-Type: application/json" -d '{"text":"this will fail please"}'
# چند ثانیه بعد: وضعیت پیام FAILED می‌شود؛ سرویس ۲ آن را نمی‌شمارد؛ گزارش: failedMessages=1 و inSync=false
# (inSync=false بعد از شکست درست است، نه باگ — پیام ناموفق به سرویس ۲ نرسیده)

# دیدن وضعیت پیام‌ها
curl http://localhost:8080/service-1/messages -H "Authorization: Bearer <TOKEN>"
curl http://localhost:8080/service-3/report -H "Authorization: Bearer <TOKEN>"
```

توضیح کامل خط به خط: `docs/lesson-04-saga-fa.md` — توکن `<TOKEN>` را از جریان لاگین UAA در بخش بعد بگیر (درس ۷).


## UAA و SSO — لاگین مرکزی استاندارد (درس ۷)

صفحه‌ی لاگین فقط یکی است و مال **UAA** است (همان `auth-service` که حالا یک
Authorization Server استاندارد OAuth2 + OpenID Connect است). Angular کاربر را
به صفحه‌ی لاگین UAA می‌فرستد، بعد از لاگین با یک کد یک‌بارمصرف برمی‌گردد و
کد را با توکن عوض می‌کند (Authorization Code + PKCE). هر سه سرویس و گیت‌وی
**Resource Server**‌اند: صفحه‌ی لاگین ندارند، فقط توکن UAA را با کلید عمومی
(JWKS) چک می‌کنند — دسترسی مستقیم به سرویس‌ها هم بدون توکن 401 می‌گیرد.
سرویس ۳ توکن کاربر را هنگام تماس با سرویس ۱ و ۲ جلو می‌فرستد (Token Relay).

- کلید خصوصی RSA امضا فقط در **Vault** است (مسیر `secret/uaa`) و فقط UAA آن را
  می‌خواند؛ کلید عمومی از `http://localhost:8084/oauth2/jwks` منتشر می‌شود.
  (درس ۵ کلید مشترک HS256 بود و گیت‌وی هم به Vault وصل بود؛ آن جریان کنار رفت.)
- آدرس UAA ثابت است (`http://localhost:8084` — همان issuer داخل توکن‌ها) و
  لاگین از گیت‌وی نمی‌گذرد؛ بقیه‌ی سرویس‌ها مثل قبل از راه Eureka و `lb://`
  پیدا می‌شوند و هیچ IP ثابتی در کد نیست.
- **کاربر دمو (فقط برای آموزش):** نام کاربری `vahid` — رمز `1234` (هش BCrypt،
  در حافظه). کلاینت ثبت‌شده `angular-app` است (عمومی، PKCE اجباری).
- access_token یک ساعت اعتبار دارد؛ refresh token در این نسخه نیست.
- **Vault حالت dev است** (داده‌ها در حافظه‌اند؛ با ری‌استارت Vault کلید پاک
  می‌شود و باید `scripts/seed-vault.sh` را دوباره اجرا کنی و UAA را ری‌استارت کنی).

توضیح کامل خط به خط: `docs/lesson-07-uaa-sso-fa.md`
(درس ۵ و ۶ برای فهم پایه‌ی JWT و Angular خواندنی‌اند، ولی بخش لاگینشان با درس ۷ جایگزین شده.)

## رابط Angular — پیام‌ها و گزارش، لاگین در UAA (درس ۶ + ۷)

صفحه‌ی وب (Angular 20، راست‌به‌چپ، فارسی):

- **ورود:** فرم لاگین ندارد؛ دکمه‌ی «ورود با SSO» مرورگر را به صفحه‌ی لاگین
  UAA می‌فرستد و برگشتش به `/callback` است (درس ۷). توکن‌ها در
  `sessionStorage` می‌مانند و خروج، خروج مرکزی از UAA است.
- **پیام‌ها:** لیست پیام‌ها با برچسب وضعیت + فرم ساخت پیام (از راه گیت‌وی، با توکن).
- **گزارش:** شش کارت آماری از `/service-3/report` + جدول پیام‌های گزارش.

```bash
# در پوشه‌ی frontend (بعد از اینکه بک‌اند مثل بالا بالا آمد):
npm install   # فقط بار اول
npm start     # سرور توسعه روی http://localhost:4200
npm run build # خروجی نهایی در frontend/dist/frontend/browser
```

توضیح کامل: `docs/lesson-06-angular-ui-fa.md` و برای لاگین `docs/lesson-07-uaa-sso-fa.md`

## تکنولوژی

Java 21 · Spring Boot 3.4.1 · Spring Cloud 2024.0.0 (Eureka, Gateway) · Spring Authorization Server (OAuth2/OIDC) · Maven · RabbitMQ · HashiCorp Vault · Angular · Kubernetes
