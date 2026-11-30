# Microservices Learning — پروژه آموزشی میکروسرویس

پروژه‌ای آموزشی برای یادگیری عملی میکروسرویس با **Java 21** و **Spring Boot 3** و **Spring Cloud** — هدف: پذیرش در آگهی Senior Java Developer (کارگزاری مفید).

## معماری

```
                    ┌─────────────────┐
                    │  Angular UI     │  (بعداً)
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

## اجرا (به ترتیب)

```bash
# 0. RabbitMQ — اول از همه (بدون آن POST سرویس ۱ خطا می‌دهد)
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management
# پنل مدیریت: http://localhost:15672 (guest / guest)

# 1. رجیستری
cd eureka-server && mvn spring-boot:run

# 2. گیت‌وی
cd api-gateway && mvn spring-boot:run

# 3. سرویس ۱
cd service-1 && mvn spring-boot:run

# 4. سرویس ۲
cd service-2 && mvn spring-boot:run

# 5. سرویس ۳
cd service-3 && mvn spring-boot:run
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

## تکنولوژی

Java 21 · Spring Boot 3.4.1 · Spring Cloud 2024.0.0 (Eureka, Gateway) · Maven · RabbitMQ · HashiCorp Vault · Angular · Kubernetes
