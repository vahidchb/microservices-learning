# Microservices Learning — پروژه آموزشی میکروسرویس بانکی

پروژه‌ای آموزشی برای یادگیری عملی میکروسرویس با **Java 21** و **Spring Boot 3.4.1** و
**Spring Cloud 2024.0.0** — هدف: پذیرش در آگهی Senior Java Developer (کارگزاری مفید).

بیزینس فعلی (درس ۸): حساب بانکی، انبار و موجودی، سفارش و درگاه پرداخت الکی،
با Saga و PostgreSQL برای هر سرویس و Redis و Outbox و Idempotency و Resilience4j
و Virtual Threads. بیزینس پیام‌های درس‌های ۱ تا ۷ حذف شده است؛ متن درس‌ها در `docs/` مانده.

## ماژول‌ها

| ماژول | پورت | توضیح |
|---|---|---|
| eureka-server | 8761 | رجیستری سرویس‌ها |
| api-gateway | 8080 | ورودی API؛ مسیریابی، چک توکن UAA، Rate Limit با Redis |
| account-service | 8081 | حساب بانکی، موجودی، دفتر تراکنش — دیتابیس account_db |
| inventory-service | 8082 | کالا، قیمت، موجودی، رزرو — دیتابیس inventory_db، کش Redis |
| order-service | 8083 | سفارش، شروع Saga، Outbox، داشبورد — دیتابیس order_db |
| auth-service (UAA) | 8084 | لاگین مرکزی SSO — OAuth2 + OpenID Connect، کلید RSA از Vault |
| payment-service | 8085 | درگاه پرداخت الکی، کم‌کردن پول از حساب — دیتابیس payment_db |
| frontend (Angular) | 4200 | داشبورد بانکی؛ لاگین در UAA |

زیرساخت: PostgreSQL :5432، Redis :6379، RabbitMQ :5672/:15672، Vault :8200.

## اجرا

دستور کامل اجرا روی ویندوز، با همه‌ی داده‌ها روی درایو D، در
[درس ۸](docs/lesson-08-banking-business-fa.md) آمده است.
خلاصه: کانتینرهای PostgreSQL و Redis و RabbitMQ و Vault را بالا بیاور،
چهار دیتابیس بساز، `bash scripts/seed-vault.sh` را اجرا کن،
`mvn package -DskipTests` بزن و سرویس‌ها را به ترتیب eureka، UAA، gateway،
account، inventory، order، payment اجرا کن. بعد در `frontend` دستور
`npm.cmd start` و مرورگر روی http://localhost:4200 — لاگین vahid / 1234.

Docker Compose و Kubernetes هنوز نیامده‌اند؛ پروژه در مرحله‌ی توسعه است.
