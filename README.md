# Microservices Learning — پروژه آموزشی میکروسرویس

پروژه‌ای آموزشی برای یادگیری عملی میکروسرویس با **Java 21** و **Spring Boot 3** و **Spring Cloud** — هدف: پذیرش در آگهی Senior Java Developer (کارگزاری مفید).

## معماری

```
                    ┌─────────────────┐
                    │  Angular UI     │  :4200
                    └────────┬────────┘
                             │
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
- **Vault** کلید JWT را نگه می‌دارد؛ **Saga** تراکنش توزیع‌شده را مدیریت می‌کند؛ **Kubernetes** استقرار نهایی است.

## ماژول‌ها (فعلاً)

| ماژول | پورت | توضیح |
|---|---|---|
| eureka-server | 8761 | رجیستری سرویس‌ها |
| api-gateway | 8080 | تنها ورودی؛ مسیریابی به سرویس‌ها |
| service-1 | 8081 | پیام + محاسبه ساده + انتشار رویداد به RabbitMQ |
| service-2 | 8082 | گرفتن رویداد از RabbitMQ + آمار |
| service-3 | 8083 | خواندن REST از سرویس ۱ و ۲ + گزارش |
| auth-service | 8084 | لاگین + صدور JWT (کلید امضا از Vault می‌آید) |
| frontend (Angular) | 4200 | لاگین + لیست پیام‌ها + گزارش — فقط با گیت‌وی حرف می‌زند |
| Vault (dev) | 8200 | نگه‌داشتن کلید امضای JWT — در هیچ فایل کد/yaml نیست |

## اجرا (به ترتیب)

```bash
# 0. Vault — اول از همه (کلید JWT را نگه می‌دارد؛ auth-service و گیت‌وی در استارتاپ از آن می‌خوانند)
docker run -d --name vault -p 8200:8200 -e VAULT_DEV_ROOT_TOKEN_ID=root hashicorp/vault server -dev -dev-listen-address=0.0.0.0:8200
# ساخت کلید تصادفی و ذخیره آن در Vault (مسیر secret/jwt):
bash scripts/seed-vault.sh
# پنل Vault: http://localhost:8200/ui (توکن: root)

# 1. RabbitMQ — (بدون آن POST سرویس ۱ خطا می‌دهد)
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management
# پنل مدیریت: http://localhost:15672 (guest / guest)

# 2. رجیستری
cd eureka-server && mvn spring-boot:run

# 3. گیت‌وی
cd api-gateway && mvn spring-boot:run

# 4. سرویس ۱
cd service-1 && mvn spring-boot:run

# 5. سرویس ۲
cd service-2 && mvn spring-boot:run

# 6. سرویس ۳
cd service-3 && mvn spring-boot:run

# 7. سرویس احراز هویت
cd auth-service && mvn spring-boot:run
```

## تست سریع

```bash
# ساخت پیام (مستقیم)
curl -X POST http://localhost:8081/messages -H "Content-Type: application/json" -d "{\"text\": \"hello microservices world\"}"

# لیست پیام‌ها
curl http://localhost:8081/messages

# از طریق گیت‌وی (StripPrefix یعنی /service-1 حذف می‌شود)
curl http://localhost:8080/service-1/messages

# پیام‌های رسیده به سرویس ۲ (از طریق RabbitMQ — چند ثانیه بعد از POST)
curl http://localhost:8080/service-2/received

# آمار سرویس ۲
curl http://localhost:8080/service-2/stats

# گزارش سرویس ۳ (از طریق گیت‌وی — چند ثانیه بعد از POST صبر کن تا RabbitMQ پیام را به سرویس ۲ برساند، وگرنه inSync=false می‌بینی)
curl http://localhost:8080/service-3/report

# داشبورد Eureka
http://localhost:8761
```

## ساگا (Saga) — تراکنش توزیع‌شده با رویداد (درس ۴)

تراکنش «ساختن و پردازش یک پیام» سه قدم محلی دارد: سرویس ۱ ذخیره می‌کند (`CREATED`)، سرویس ۲ پردازش می‌کند (`PROCESSED`)، سرویس ۳ گزارش می‌دهد. اگر پردازش خراب شود، سرویس ۱ پیام را `FAILED` علامت می‌زند (جبران — پیام حذف نمی‌شود).

**محرک شکست (فقط برای دمو):** اگر متن پیام شامل کلمه‌ی `fail` باشد، سرویس ۲ پردازش را ناموفق فرض می‌کند. این منطق واقعی نیست؛ در سیستم واقعی شکست یعنی یک خطای واقعی.

```bash
# مسیر موفق
curl -X POST http://localhost:8080/service-1/messages -H "Content-Type: application/json" -d '{"text":"hello saga world"}'
# چند ثانیه بعد: وضعیت پیام PROCESSED می‌شود؛ گزارش: processedMessages=1، failedMessages=0، inSync=true

# مسیر شکست
curl -X POST http://localhost:8080/service-1/messages -H "Content-Type: application/json" -d '{"text":"this will fail please"}'
# چند ثانیه بعد: وضعیت پیام FAILED می‌شود؛ سرویس ۲ آن را نمی‌شمارد؛ گزارش: failedMessages=1 و inSync=false
# (inSync=false بعد از شکست درست است، نه باگ — پیام ناموفق به سرویس ۲ نرسیده)

# دیدن وضعیت پیام‌ها
curl http://localhost:8080/service-1/messages
curl http://localhost:8080/service-3/report
```

توضیح کامل خط به خط: `docs/lesson-04-saga-fa.md`

## Vault + JWT — لاگین با توکن که بین سرویس‌ها شناخته شود (درس ۵)

کلید امضای JWT در **Vault** است (مسیر `secret/jwt`) و در **هیچ** فایل کد یا `application.yml` نیست — در `application.yml` فقط آدرس Vault و مسیر راز نوشته شده. `auth-service` در استارتاپ کلید را از Vault می‌خواند و با آن توکن امضا می‌کند؛ گیت‌وی همان کلید را از Vault می‌خواند و امضای توکن را قبل از مسیریابی چک می‌کند (فیلتر `JwtAuthFilter`).

**کاربر دمو (فقط برای آموزش):** نام کاربری `vahid` — رمز `1234`. در سیستم واقعی کاربر و رمز از دیتابیس می‌آیند و رمز هش‌شده مقایسه می‌شود.

```bash
# ۱. لاگین — توکن را بگیر (مسیر /auth عمومی است، توکن نمی‌خواهد)
curl -X POST http://localhost:8080/auth/login -H "Content-Type: application/json" -d '{"username":"vahid","password":"1234"}'
# جواب: {"token":"eyJhbGciOiJIUzI1NiJ9..."} — توکن را کپی کن

# ۲. با توکن: 200
curl http://localhost:8080/service-1/messages -H "Authorization: Bearer <TOKEN>"

# ۳. بدون توکن: 401
curl http://localhost:8080/service-1/messages

# ۴. با توکن دست‌کاری‌شده: 401
curl http://localhost:8080/service-1/messages -H "Authorization: Bearer <TOKEN>xxxx"

# ۵. گزارش با توکن: 200
curl http://localhost:8080/service-3/report -H "Authorization: Bearer <TOKEN>"
```

- توکن **۱ ساعت** اعتبار دارد؛ بعد از آن گیت‌وی آن را رد می‌کند و باید دوباره لاگین کنی.
- **نکته مهم:** فقط گیت‌وی توکن را چک می‌کند. سرویس‌های ۱ و ۲ و ۳ خودشان هنوز اعتبارسنجی نمی‌کنند — یعنی اگر کسی مستقیم به پورت 8081 بزند، بدون توکن هم جواب می‌گیرد. در محیط واقعی هر سرویس هم باید خودش توکن را چک کند؛ اینجا گیت‌وی وسیله‌ی آموزش است.
- **Vault حالت dev است** (داده‌ها در حافظه‌اند؛ با ری‌استارت Vault کلید پاک می‌شود و باید `scripts/seed-vault.sh` را دوباره اجرا کنی و سرویس‌ها را ری‌استارت کنی). در محیط واقعی Vault با ذخیره‌ی دائمی و احراز هویت AppRole/Kubernetes بالا می‌آید، نه dev.

توضیح کامل خط به خط: `docs/lesson-05-vault-jwt-fa.md`

## رابط Angular — لاگین، پیام‌ها و گزارش (درس ۶)

صفحه‌ی وب (Angular 20، راست‌به‌چپ، فارسی) که همه‌ی کارها را از راه **گیت‌وی** انجام می‌دهد — هیچ‌وقت مستقیم به سرویس‌ها وصل نمی‌شود:

- **لاگین:** نام کاربری + رمز → `POST /auth/login` → توکن در `localStorage` ذخیره می‌شود. اینترسپتور توکن را به‌صورت `Authorization: Bearer` به همه‌ی درخواست‌ها اضافه می‌کند. اگر توکن رد شود (401)، صفحه‌ی لاگین با پیام «نشست تمام شد — دوباره لاگین کن» برمی‌گردد.
- **پیام‌ها:** لیست پیام‌ها با برچسب وضعیت (`ساخته شده` / `پردازش شده` / `ناموفق`) + فرم ساخت پیام. بعد از ساخت، لیست ۴ بار با فاصله‌ی ۲ ثانیه تازه می‌شود تا `CREATED` به `PROCESSED` عوض شود؛ دکمه‌ی «تازه‌سازی» هم هست.
- **گزارش:** شش کارت آماری از `/service-3/report` (همه‌ی پیام‌ها، پردازش‌شده، ناموفق، همه‌ی کلمه‌ها، میانگین کلمه، همگام بودن) + جدول پیام‌های گزارش.

**کاربر دمو (فقط برای آموزش):** نام کاربری `vahid` — رمز `1234`.

```bash
# در پوشه‌ی frontend (بعد از اینکه بک‌اند مثل بالا بالا آمد):
npm install   # فقط بار اول
npm start     # سرور توسعه روی http://localhost:4200
npm run build # خروجی نهایی در frontend/dist/frontend/browser
```

- **CORS:** مرورگر صفحه‌ی `:4200` را از صفحه‌ی `:8080` جدا می‌داند، پس گیت‌وی با `globalcors` به `localhost:4200` و `127.0.0.1:4200` اجازه داده و فیلتر JWT درخواست preflight (`OPTIONS`) را بدون توکن رد می‌کند. بدون این دو تغییر، مرورگر همه‌ی درخواست‌ها را دور می‌انداخت — در حالی که همان درخواست‌ها با `curl` کار می‌کردند.
- توکن در `localStorage` است (با رفرش صفحه لازم نیست دوباره لاگین کنی)؛ خروج توکن را پاک می‌کند.

توضیح کامل خط به خط: `docs/lesson-06-angular-ui-fa.md`

## تکنولوژی

Java 21 · Spring Boot 3.4.1 · Spring Cloud 2024.0.0 (Eureka, Gateway) · Maven · RabbitMQ · HashiCorp Vault · Angular · Kubernetes
