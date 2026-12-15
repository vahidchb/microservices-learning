# درس ۱ — فونداسیون: Eureka و Gateway و Service-1

> این درس اول از همه خوانده می‌شود. در این قدم فقط سه چیز داریم: **رجیستری (Eureka)**، **در ورودی (API Gateway)** و **سرویس ۱**. بقیه‌ی پروژه (RabbitMQ و سرویس ۲ و ۳ و Saga و لاگین و Angular) در درس‌های بعدی روی همین فونداسیون سوار شده‌اند؛ هرجا در کد فعلی چیزی اضافه‌تر دیدی، در متن درس گفته‌ام مال کدام درس است و فعلاً از رویش رد شو.

## ۱) نقشه‌ی سیستم در درس ۱

```
کاربر ──► api-gateway :8080 ──► service-1 :8081
                │                      │
                └────► eureka-server :8761 ◄────┘
                       (هر دو خودشان را اینجا ثبت می‌کنند)
```

- **Eureka** دفتر تلفن سیستم است: هر سرویس موقع بالا آمدن اسم و آدرسش را آنجا ثبت می‌کند تا بقیه با **اسم** پیدایش کنند، نه با IP و پورت هاردکد.
- **Gateway** تنها در ورودی است: درخواست اول به او می‌رسد و او تصمیم می‌گیرد به کدام سرویس برود.
- **Service-1** بیزینس ساده‌ی ما را دارد: پیام ذخیره می‌کند و تعداد کلمه و کاراکترش را می‌شمارد.

## ۲) ساختار پروژه و پوم پدر (`pom.xml` در ریشه)

پروژه یک **multi-module Maven** است: یک پوم پدر و زیرش هر سرویس یک ماژول با پوم خودش. پدر سه کار می‌کند:

1. **نسخه‌ها را یکجا نگه می‌دارد:** `java.version=21` و جفت **Spring Boot 3.4.1 + Spring Cloud 2024.0.0**. این دو باید جفتی باشند که تیم Spring با هم تستشان کرده؛ نسخه‌ی ناهماهنگ گیت‌وی را خراب می‌کند (در عمل دیدیم: Boot 3.3.5 با Cloud 2023.0.5 روی هر درخواست روت‌شده `NoSuchMethodError` می‌داد).
2. **BOM وارد می‌کند** (`spring-boot-dependencies` و `spring-cloud-dependencies` با `scope=import`): یعنی نسخه‌ی تک‌تک کتابخانه‌ها را پدر تعیین می‌کند و در پوم هر ماژول فقط اسم وابستگی را می‌نویسی، بدون نسخه.
3. **دو تنظیم حیاتی کامپایلر و بیلد:**
   - `-parameters`: نام پارامترهای متد در بایت‌کد حفظ می‌شود تا Spring بتواند `@PathVariable Long id` را به `{id}` در مسیر وصل کند. بدونش `GET /messages/{id}` خطای 500 می‌دهد.
   - `repackage` در `spring-boot-maven-plugin` هر ماژول: همان چیزی که jar را **اجرایی** می‌کند (`java -jar`). بدونش jar لاغر چندکیلوبایتی می‌گیری که اجرا نمی‌شود. نکته: چون پدر ما `spring-boot-starter-parent` نیست و BOM وارد کرده‌ایم، این دو تنظیم خودکار نیستند و صریح نوشته شده‌اند.

## ۳) Eureka — رجیستری (`eureka-server`)

کل کدش همین یک کلاس است:

```java
@SpringBootApplication
@EnableEurekaServer
public class EurekaServerApplication { ... }
```

- `@EnableEurekaServer` یعنی «این برنامه دفتر تلفن است».
- در `application.yml`: پورت **8761**، اسم `eureka-server`، و دو تنظیم مهم: `register-with-eureka: false` و `fetch-registry: false` — یعنی خود رجیستری نه خودش را ثبت می‌کند نه از کسی لیست می‌گیرد؛ او منبع لیست است.
- داشبوردش را در مرورگر ببین: `http://localhost:8761` — هر سرویس که بالا بیاید اسمش آنجا ظاهر می‌شود.

## ۴) Gateway — در ورودی (`api-gateway`)

گیت‌وی کد جاوای زیادی ندارد؛ قلبش تنظیمات روت در `application.yml` است. یک روت نمونه:

```yaml
- id: service-1
  uri: lb://service-1
  predicates:
    - Path=/service-1/**
  filters:
    - StripPrefix=1
```

خط‌به‌خط:

- `Path=/service-1/**`: هر درخواستی که مسیرش با `/service-1/` شروع شود مال این روت است.
- `lb://service-1`: آدرس مقصد هاردکد نیست؛ `lb` یعنی **Load Balanced** — گیت‌وی از Eureka می‌پرسد «service-1 کجاست؟» و اگر چند نمونه باشد بینشان پخش می‌کند.
- `StripPrefix=1`: تکه‌ی اول مسیر (`/service-1`) قبل از فرستادن حذف می‌شود؛ پس `GET /service-1/messages` به سرویس ۱ به‌صورت `GET /messages` می‌رسد. سرویس ۱ اصلاً نمی‌داند گیت‌وی‌ای در کار است.

دو نکته‌ی مهم:

- گیت‌وی **WebFlux** است (غیرهم‌زمان و سبک)، نه `spring-boot-starter-web` معمولی؛ برای همین در پومش starter وب نیست.
- گیت‌وی هم خودش را در Eureka ثبت می‌کند (`spring.application.name=api-gateway`) و آدرس Eureka را از `eureka.client.service-url.defaultZone` می‌خواند. تنها آدرس هاردکد سیستم همین آدرس رجیستری است — بقیه همه با اسم پیدا می‌شوند.
- در کد فعلی روت‌های service-2 و service-3 هم هستند (درس ۲ و ۳) و تنظیم CORS برای Angular (درس ۶)؛ فعلاً فقط روت service-1 را بخوان.

## ۵) Service-1 — چهار لایه

سرویس ۱ در چهار لایه نوشته شده؛ هر لایه یک کار:

### لایه‌ی مدل — `model/Message.java`

```java
public record Message(Long id, String text, int wordCount, int charCount,
                      LocalDateTime createdAt, MessageStatus status) {}
```

`record` یعنی کلاس ساده و **تغییرناپذیر** فقط برای نگه‌داشتن داده؛ getter و equals و toString خودش ساخته می‌شود. فیلد `status` مال Saga است (درس ۴)؛ در درس ۱ همیشه `CREATED` است.

### لایه‌ی ذخیره — `repository/MessageRepository.java`

دیتابیس نداریم؛ پیام‌ها در حافظه‌اند:

- `ConcurrentHashMap` به‌جای `HashMap` معمولی: امن برای چند Thread هم‌زمان. اگر دو درخواست هم‌زمان پیام بسازند، داده خراب نمی‌شود. این اولین نکته‌ی **Concurrency** پروژه است.
- `AtomicLong` برای ساختن id یکتا: `getAndIncrement()` اتمیک است؛ دو Thread هم‌زمان id تکراری نمی‌گیرند.
- `findById` مقدار `Optional<Message>` برمی‌گرداند: یعنی «شاید باشد، شاید نباشد» را در خود تایپ می‌گوییم، نه با null.

### لایه‌ی بیزینس — `service/MessageService.java`

- `createMessage`: تعداد کلمه (`trim().split("\\s+")`) و کاراکتر را می‌شمارد، ذخیره می‌کند و برمی‌گرداند. در کد فعلی بعد از ذخیره یک رویداد به RabbitMQ هم منتشر می‌شود — آن تکه مال درس ۲ است، فعلاً ردش کن. ترتیب مهم است: **اول ذخیره، بعد خبر کردن**؛ ذخیره منبع حقیقت است.
- وابستگی‌ها با **constructor injection** می‌آیند (`MessageService(MessageRepository repository, ...)`): کلاس خودش وابستگی نمی‌سازد، Spring به او می‌دهد. همین است که تست‌پذیری و تمیزی کد را می‌سازد.

### لایه‌ی API — `controller/MessageController.java`

```java
@RestController
@RequestMapping("/messages")
public class MessageController {
    @PostMapping   // ساخت پیام
    @GetMapping    // لیست همه
    @GetMapping("/{id}")  // یک پیام
}
```

- `@RestController` یعنی خروجی متدها مستقیم JSON می‌شود.
- ورودی ساخت پیام یک record کوچک تو در تو است: `CreateMessageRequest(String text)` با `@RequestBody` از بدنه‌ی JSON خوانده می‌شود.
- `getMessageById` با `Optional` کار می‌کند: بود `200` با پیام، نبود `404` — با `ResponseEntity` و بدون if اضافه.

## ۶) ترتیب اجرا و تست درس ۱

1. Eureka (8761) ← 2. Gateway (8080) ← 3. Service-1 (8081)
2. بعد از بالا آمدن، حدود **۴۰ ثانیه** صبر کن: کش رجیستری گیت‌وی با تأخیر تازه می‌شود و قبلش ممکن است `503 No servers available` بگیری؛ این خطا نیست، تأخیر ذاتی کشف سرویس است.
3. تست: ساخت پیام از راه گیت‌وی و خواندنش:

```bash
curl -X POST http://localhost:8080/service-1/messages -H "Content-Type: application/json" -d "{\"text\": \"hello microservices world\"}"
curl http://localhost:8080/service-1/messages
```

نکته: در سیستم فعلی، بعد از درس ۷، این درخواست‌ها توکن SSO می‌خواهند؛ در درس ۱ هنوز لاگینی در کار نبود. وقتی روی سیستم خودت اجرا می‌کنیم، اول همین فونداسیون را می‌بینی و بعد لایه‌لایه جلو می‌رویم.

## ۷) جمع‌بندی درس ۱

- رجیستری یعنی پیدا کردن سرویس با **اسم**، نه IP.
- گیت‌وی یعنی **یک در** برای همه‌ی سرویس‌ها، با روت و فیلتر.
- سرویس یعنی چهار لایه‌ی تمیز: مدل، ذخیره، بیزینس، API.
- Concurrency از همین‌جا شروع می‌شود: `ConcurrentHashMap` و `AtomicLong`.

قدم بعدی: درس ۲ — سرویس ۲ و RabbitMQ؛ پیام چطور بدون صدا زدن مستقیم، از سرویس ۱ به سرویس ۲ می‌رسد.
