# درس ۲ — سرویس ۲ + RabbitMQ (ارتباط ناهمزمان بین سرویس ۱ و ۲)

> وضعیت: ساخته و سرتاسر تست شده (۲۹ نوامبر ۲۰۲۶). پوش شده — کامیت `fd20205d` روی `vahidchb/microservices-learning` (۳۰ نوامبر ۲۰۲۶).

## ۱. ایده در یک جمله

سرویس ۱ وقتی پیام می‌سازد، یک «رویداد» (`message.created`) به RabbitMQ می‌فرستد؛
سرویس ۲ آن را از صف می‌خواند و آمار می‌سازد. سرویس ۱ **منتظر سرویس ۲ نمی‌ماند** —
به همین می‌گویند **ناهمزمان (async)**. اگر سرویس ۲ خاموش باشد، پیام در صف می‌ماند
و وقتی بالا آمد، خوانده می‌شود؛ چیزی گم نمی‌شود.

قیاس: RabbitMQ اداره پست است؛ Exchange اداره پست مرکزی، Queue صندوق پستی،
Routing Key آدرس روی پاکت، و Binding قانونی که می‌گوید «پاکت با این آدرس، به این صندوق برود».

## ۲. چی اضافه شد (۸ فایل جدید + ۴ تغییر)

```
service-2/                          ← ماژول جدید، پورت 8082
├── pom.xml
└── src/main/java/com/vahid/microservices/service2/
    ├── Service2Application.java    ← @EnableRabbit + @EnableDiscoveryClient
    ├── config/RabbitConfig.java    ← Exchange + Queue + Binding + JSON converter
    ├── model/MessageEvent.java     ← شکل رویداد (کپیِ سرویس ۱)
    ├── model/ReceivedMessage.java  ← پیام دریافتی + receivedAt
    ├── repository/ReceivedMessageRepository.java  ← حافظه + آمار (AtomicLong)
    ├── listener/MessageListener.java              ← @RabbitListener
    └── controller/ReceivedController.java         ← GET /received و /stats

service-1/ (تغییر)
├── pom.xml                         ← spring-boot-starter-amqp اضافه شد
├── config/RabbitConfig.java        ← همان Exchange/Queue/Binding (تکرار عمدی)
├── messaging/MessageEvent.java     ← رویداد
├── messaging/MessageEventPublisher.java  ← RabbitTemplate.convertAndSend
├── service/MessageService.java     ← بعد از save، رویداد را منتشر می‌کند
└── application.yml                 ← spring.rabbitmq.host/port

api-gateway/src/main/resources/application.yml  ← روت service-2 اضافه شد
pom.xml (پدر)                                   ← <module>service-2</module>
README.md                                       ← جدول ماژول‌ها + ترتیب اجرا + تست
```

## ۳. RabbitConfig — خط‌به‌خط (در هر دو سرویس یکی است)

```java
public static final String EXCHANGE_NAME = "messages.exchange";
public static final String QUEUE_NAME = "messages.created.queue";
public static final String ROUTING_KEY = "message.created";
```
اسم‌ها ثابت‌اند تا اشتباه تایپی پیش نیاید. **چرا در هر دو سرویس تکرار شده؟**
چون سرویس‌ها کد مشترک ندارند؛ فقط روی «قرارداد» توافق دارند: اسم Exchange و Queue
و شکل JSON پیام. اگر یکی را عوض کنی، آن یکی پیام را نمی‌فهمد.

```java
@Bean public Queue messagesCreatedQueue() {
    return new Queue(QUEUE_NAME, true); // true = durable: با ری‌استارت RabbitMQ پاک نشود
}
@Bean public TopicExchange messagesExchange() {
    return new TopicExchange(EXCHANGE_NAME);
}
@Bean public Binding messagesCreatedBinding(Queue q, TopicExchange ex) {
    return BindingBuilder.bind(q).to(ex).with(ROUTING_KEY);
}
```
- **Queue** صندوق پستی است؛ پیام‌ها در آن می‌مانند تا خوانده شوند.
- **TopicExchange** بر اساس Routing Key تصمیم می‌گیرد پیام به کدام صف برود.
  (Direct هم همین کار را می‌کند، ولی Topic بعداً اجازه می‌دهد با `message.*` چند نوع رویداد را یکجا بگیریم.)
- **Binding** سیم‌کشی است: «پیام با کلید `message.created` را ببر به این صف».

```java
@Bean public Jackson2JsonMessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
    return new Jackson2JsonMessageConverter(objectMapper);
}
```
پیام به‌صورت JSON می‌رود و می‌آید، نه بایت خام. `ObjectMapper` خود اسپرینگ را می‌گیریم
تا `LocalDateTime` درست سریالایز شود (بدون آن، تاریخ خراب می‌شود).

## ۴. فرستنده در سرویس ۱ — سه تکه

**MessageEvent** — قرارداد JSON (در هر دو سرویس با همان اسم فیلدها):
```java
public record MessageEvent(Long messageId, String text, int wordCount, int charCount, LocalDateTime createdAt) {}
```

**MessageEventPublisher** — تنها جایی که سرویس ۱ با RabbitMQ حرف می‌زند:
```java
rabbitTemplate.convertAndSend(EXCHANGE_NAME, ROUTING_KEY, event);
```
`convertAndSend` یعنی: «این آبجکت را به JSON تبدیل کن، بده به Exchange، با این Routing Key».
بعدش برمی‌گردد؛ منتظر کسی نمی‌ماند.

**MessageService.createMessage** — ترتیب مهم است:
```java
Message saved = repository.save(text, wordCount, charCount);
eventPublisher.publishMessageCreated(saved);  // اول ذخیره، بعد انتشار
return saved;
```
اول ذخیره، بعد انتشار: اگر انتشار ناموفق بود، پیام در سرویس ۱ هست ولی سرویس ۲ خبر نمی‌شود.
ذخیره = منبع حقیقت. و یک صداقت: اگر RabbitMQ خاموش باشد، این POST خطای ۵۰۰ می‌دهد —
چون انتشار را قورت ندادیم. در محصول واقعی با Outbox حل می‌شود؛ در پروژه آموزشی همین
خطا خودش درس است: «وابستگی ناهمزمان هم وابستگی است».

## ۵. گیرنده در سرویس ۲ — دو تکه

**MessageListener** — قلب ارتباط ناهمزمان:
```java
@RabbitListener(queues = RabbitConfig.QUEUE_NAME)
public void onMessageCreated(MessageEvent event) {
    log.info("پیام {} از صف رسید: {} کلمه", event.messageId(), event.wordCount());
    repository.save(event);
}
```
- این متد را سرویس ۱ صدا نمی‌زند و هیچ HTTP‌ای در کار نیست.
- RabbitMQ پیام را می‌رساند، اسپرینگ JSON را به `MessageEvent` تبدیل می‌کند،
  و متد روی یک Thread جدا (از استخر لیستنر) اجرا می‌شود — هم‌زمان با درخواست‌های HTTP.
- `@EnableRabbit` در `Service2Application` همین لیستنرها را فعال می‌کند؛ بدون آن، متد هیچ‌وقت صدا نمی‌شود.

**ReceivedMessageRepository** — دوباره `ConcurrentHashMap` و `AtomicLong` (همان درس کانکارنسی درس ۱):
لیستنر روی Thread جدا می‌نویسد و کنترلر روی Thread های HTTP می‌خواند؛
بدون این دو، دو Thread هم‌زمان داده را خراب می‌کردند. آمار اینجاست:
```java
public double averageWords() {
    long count = store.size();
    if (count == 0) return 0;
    return (double) totalWords.get() / count;
}
```

**ReceivedController** — سه اندپوینت:
- `GET /received` — همه پیام‌های رسیده از صف
- `GET /received/{id}` — یک پیام (مثل سرویس ۱، نبود = ۴۰۴)
- `GET /stats` — `{totalMessages, totalWords, averageWords}`

## ۶. اجرا — ترتیب مهم است (اول RabbitMQ)

روی کامپیوتر خودت (با داکر):
```bash
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management
```
پنل مدیریت: `http://localhost:15672` — کاربر و رمز: `guest` / `guest`.
(بدون داکر: نصب مستقیم RabbitMQ روی ویندوز هم هست — Erlang بعد RabbitMQ — ولی داکر ساده‌تر است.)

بعد، به ترتیب (هر کدام یک ترمینال جدا):
```bash
# 1. Eureka  2. Gateway  3. service-1  4. service-2
cd eureka-server && mvn spring-boot:run
cd api-gateway && mvn spring-boot:run
cd service-1 && mvn spring-boot:run
cd service-2 && mvn spring-boot:run
```

**قبل از اجرا روی کامپیوتر خودت، این سه را بفرست (هنوز نفرستادی):**
```bash
docker --version
java -version
```
و بگو IntelliJ ات Community است یا Ultimate — چون RabbitMQ بدون داکر، مسیر نصبش فرق می‌کند.

## ۷. تست — همان چیزی که اینجا اجرا شد و سبز شد

```bash
# ساخت پیام از طریق گیت‌وی (اگر ۵۰۳ گرفتی: ~۴۰ ثانیه صبر کن — کش گیت‌وی هر ۳۰ ثانیه تازه می‌شود)
curl -X POST http://localhost:8080/service-1/messages -H "Content-Type: application/json" -d '{"text":"hello rabbit world"}'
# → {"id":1,"text":"hello rabbit world","wordCount":3,"charCount":18,...}

# پیام رسیده به سرویس ۲ (از طریق گیت‌وی)
curl http://localhost:8080/service-2/received
# → [{"messageId":1,"text":"hello rabbit world","wordCount":3,"charCount":18,
#      "createdAt":"...14:43:29...","receivedAt":"...14:43:30..."}]
#      یعنی ~۰٫۵ ثانیه بعد از ساخت، از صف رسید.

curl http://localhost:8080/service-2/stats
# → {"totalMessages":1,"totalWords":3,"averageWords":3.0}

# پیام دوم برای دیدن جمع‌شدن آمار:
curl -X POST http://localhost:8080/service-1/messages -H "Content-Type: application/json" -d '{"text":"second message for stats test with more words"}'
curl http://localhost:8080/service-2/stats
# → {"totalMessages":2,"totalWords":11,"averageWords":5.5}
```

تأییدهای دیگر که چک شد: داشبورد Eureka هر سه سرویس را نشان می‌دهد
(`API-GATEWAY`، `SERVICE-1`، `SERVICE-2`) و صف `messages.created.queue`
بعد از خواندن، ۰ پیام دارد (خالی شد). لاگ سرویس ۲ هم می‌گوید:
`پیام 1 از صف رسید: 3 کلمه`.

## ۸. سه نکته صادقانه از همین ساخت

1. **Maven در این ماشین مجازی (VM) دانلود جدید را ۴۰۳ می‌دهد** — در حالی که `curl`
   همان فایل را ۲۰۰ می‌گیرد. علت دقیقش معلوم نیست (احتمالاً فینگرپرینت TLS جاوا
   جلوی پروکسی). دور زدیم: وابستگی‌های AMQP را با `curl` در مخزن محلی Maven
   (`/root/.m2`) گذاشتیم و بیلد را آفلاین (`-o`) گرفتیم — BUILD SUCCESS.
   **روی کامپیوتر خودت این مشکل نیست؛ Maven معمولی دانلود می‌کند و کاری لازم نداری.**
2. **۵۰۳ گیت‌وی بعد از بالا آمدن، طبیعی است** — کش load-balancer حدود ۳۰ ثانیه عقب است؛
   همان درس ۱. اگر بعد از ۴۰ ثانیه هم ۵۰۳ بود، داشبورد Eureka را چک کن.
3. **اینجا RabbitMQ با apt نصب شده و در حال اجراست** (`rabbitmq-server -detached`)،
   ولی با هر ریبوت VM پاک/خاموش می‌شود و باید دوباره بالا بیاید. روی کامپیوتر خودت
   با داکر این مشکل نیست.

## ۹. قدم بعد — کدام اول؟

- **سرویس ۳ + ارتباط همزمان (REST):** سرویس ۳ از سرویس ۱ و ۲ با REST گزارش می‌سازد
  (همان «بقیه از نوع سینک» که گفتی) — و بعد Vault/JWT، Saga، Angular، Kubernetes.
- **یا کانکارنسی عمیق‌تر:** Thread و ExecutorService و CompletableFuture،
  قبل از اینکه سراغ سرویس ۳ برویم.

کدام اول؟
