# درس ۴ — الگوی ساگا (Saga) با رویدادها — تراکنش توزیع‌شده بدون تراکنش سراسری

> **وضعیت: ساخته و تست شده به‌صورت محلی — هنوز به گیت‌هاب پوش نشده است. منتظر کلمه‌ی توست («پوش کن»).**

> این درس را بعد از درس ۲ (RabbitMQ) و درس ۳ (سرویس ۳ و REST) بخوان؛ ساگا روی همان پیام‌ها و همان صف‌ها سوار می‌شود.

---

## ۱) ساگا چیست و چرا به آن نیاز داریم؟

تا درس ۳، جریان ما این بود:

1. سرویس ۱ پیام را ذخیره می‌کند.
2. سرویس ۲ آن را از RabbitMQ می‌گیرد و یک کپی ذخیره می‌کند.
3. سرویس ۳ گزارش می‌گیرد.

حالا فرض کن قدم دوم **خراب شود** — مثلاً متن پیام خراب است، یا سرویس ۲ موقع پردازش خطا می‌دهد. پیام در سرویس ۱ ذخیره شده، ولی در سرویس ۲ نیست. سیستم ما **ناهماهنگ** شده: یک سرویس می‌گوید «پیام هست»، دیگری می‌گوید «نیست».

در یک برنامه‌ی تک‌سرویسه، این مشکل را با **تراکنش دیتابیس** حل می‌کردیم: یا همه‌ی قدم‌ها با هم موفق می‌شوند، یا هیچ‌کدام (rollback). اما اینجا دو سرویس، دو حافظه‌ی جدا دارند؛ **هیچ تراکنشی نمی‌تواند روی دو سرویس کشیده شود.** دیتابیس سرویس ۱ از دیتابیس سرویس ۲ خبر ندارد.

**ساگا** جواب این مشکل است:

> ساگا یعنی یک کار بزرگ را به چند **تراکنش محلی** بشکنیم — هر سرویس فقط قدم خودش را در دیتابیس خودش کامیت می‌کند — و برای هر قدم، یک **عمل جبرانی (Compensating Action)** تعریف کنیم که اگر قدم بعدی خراب شد، اثر قدم‌های قبلی را خنثی کند.

جبران، rollback دیتابیس نیست؛ یک قدم **جدید** است که برعکس قدم قبلی عمل می‌کند. مثال واقعی: در خرید اینترنتی، اگر پرداخت موفق شد ولی انبار خالی بود، قدم جبرانی «برگرداندن پول» است — پول را واقعاً برمی‌گردانند، نه اینکه تراکنش را undo کنند.

---

## ۲) دو سبک ساگا: Choreography و Orchestration

### Choreography (هماهنگی با رویداد) — همین که ما ساختیم

- **هماهنگ‌کننده‌ی مرکزی وجود ندارد.** هر سرویس فقط به رویدادها گوش می‌دهد و وقتی نوبتش شد، قدم خودش را انجام می‌دهد و رویداد بعدی را منتشر می‌کند.
- مثل یک رقص گروهی که هر رقصنده حرکت نفر قبلی را می‌بیند و حرکت خودش را انجام می‌دهد؛ کسی از بالا فرمان نمی‌دهد.
- **مزیت:** ساده، غیرمتمرکز، هر سرویس مستقل است؛ دقیقاً همان چیزی که RabbitMQ ما از قبل دارد.
- **عیب:** وقتی قدم‌ها زیاد شوند، فهمیدن «الان تراکنش کجاست؟» سخت می‌شود؛ منطق تراکنش بین سرویس‌ها پخش شده.

### Orchestration (رهبری مرکزی)

- یک سرویسِ **هماهنگ‌کننده (Orchestrator)** هست که قدم‌به‌قدم به سرویس‌ها دستور می‌دهد: «تو ذخیره کن»، «تو پردازش کن»، «تو گزارش بده». اگر جایی خراب شد، خودش دستور جبران را می‌دهد.
- **مزیت:** کل جریان تراکنش یک‌جا دیده می‌شود و دیباگ آن راحت‌تر است.
- **عیب:** یک سرویس اضافه و یک نقطه‌ی مرکزی که اگر خراب شود، کل ساگا می‌ایستد.

**چرا ما Choreography را انتخاب کردیم؟** چون از درس ۲ به بعد، زیرساخت رویداد (Exchange و صف و Listener) آماده بود و جریان «پیام ساخته شد → پردازش شد» طبیعتاً رویدادمحور است. برای یک تراکنش سه‌قدمه، اضافه کردن یک Orchestrator، پیچیدگی بی‌مورد بود. وقتی قدم‌ها به ۶–۷ رسیدند، Orchestration را دوباره بررسی می‌کنیم.

---

## ۳) تراکنش ما: «ساختن و پردازش یک پیام»

سه قدم، سه تراکنش محلی:

| قدم | سرویس | تراکنش محلی | رویدادی که بعدش منتشر می‌شود |
|-----|-------|-------------|------------------------------|
| ۱ | سرویس ۱ | ذخیره‌ی پیام (وضعیت `CREATED`) | `message.created` (از درس ۲) |
| ۲ | سرویس ۲ | پردازش پیام و ذخیره‌ی کپی | `message.processed` (جدید) |
| ۳ | سرویس ۳ | گزارش گرفتن (فقط خواندن) | — (گزارش با REST خوانده می‌شود) |

و قدم جبرانی، وقتی قدم ۲ خراب شود:

| جبران | سرویس | چه می‌کند | رویداد |
|-------|-------|-----------|--------|
| جبران قدم ۱ | سرویس ۱ | پیام را `FAILED` علامت می‌زند (حذف نمی‌کند — سابقه‌ی خطا می‌ماند) | `message.processing.failed` (جدید، از سرویس ۲) |

### وضعیت پیام — سه حالت

```
CREATED  ──(پردازش موفق)──▶  PROCESSED
   │
   └──(پردازش ناموفق)──▶  FAILED
```

- `CREATED` یعنی «ذخیره شده، منتظر پردازش» — حالت اولیه‌ی هر پیام.
- `PROCESSED` یعنی «سرویس ۲ آن را پردازش و ذخیره کرد».
- `FAILED` یعنی «سرویس ۲ نتوانست پردازش کند و جبران انجام شد».

---

## ۴) محرک خطا — فقط برای دموی تست (منطق واقعی نیست)

برای اینکه مسیر شکست را **قطعی و قابل تکرار** تست کنیم، یک قانون ساده گذاشتیم:

> **اگر متن پیام شامل کلمه‌ی `fail` باشد (بدون توجه به بزرگ/کوچک بودن حروف)، سرویس ۲ پردازش را ناموفق فرض می‌کند.**

این یک **محرک دموی** است، نه منطق واقعی. در سیستم واقعی، شکست یعنی یک خطای واقعی — مثلاً داده‌ی نامعتبر، یا سرویسی که پایین است، یا خطای اعتبارسنجی. اینجا فقط می‌خواستیم دکمه‌ای داشته باشیم که با آن مسیر جبران را روشن کنیم.

---

## ۵) کد را خط به خط ببینیم

### ۵-۱) سرویس ۱ — `model/MessageStatus.java` (فایل جدید)

```java
public enum MessageStatus {
    CREATED,    // تازه ساخته شده، منتظر پردازش
    PROCESSED,  // سرویس ۲ پردازشش کرد
    FAILED      // پردازش ناموفق بود، جبران شد
}
```

- `enum` یعنی فقط همین سه مقدار مجازند؛ هیچ وضعیت چهارمی نمی‌شود ساخت. کامپایلر خودش جلوی غلط تایپی را می‌گیرد.

### ۵-۲) سرویس ۱ — `model/Message.java` (تغییر)

```java
public record Message(
        Long id,
        String text,
        int wordCount,
        int charCount,
        LocalDateTime createdAt,
        MessageStatus status   // ← فیلد جدید
) { }
```

- فقط یک فیلد اضافه شد؛ بقیه‌ی رکورد دست نخورده. چون `Message` یک `record` است (غیرقابل تغییر)، برای عوض کردن وضعیت نمی‌توانیم فیلد را مستقیم عوض کنیم — باید یک رکورد جدید بسازیم (بخش بعد).

### ۵-۳) سرویس ۱ — `repository/MessageRepository.java` (تغییر)

```java
// ذخیره: هر پیام جدید با وضعیت CREATED شروع می‌شود
public Message save(Message message) {
    Long id = sequence.incrementAndGet();
    Message stored = new Message(id, message.text(), message.wordCount(),
            message.charCount(), message.createdAt(), MessageStatus.CREATED);
    store.put(id, stored);
    return stored;
}
```

- مهم نیست فرستنده چه وضعیتی داده باشد؛ ذخیره همیشه `CREATED` می‌گذارد. وضعیت اولیه قانون سرویس است، نه ورودی کاربر.

```java
// تغییر وضعیت به‌صورت اتمی — قلب عمل جبران
public Optional<Message> updateStatus(Long id, MessageStatus status) {
    return Optional.ofNullable(store.computeIfPresent(id, (key, old) ->
            new Message(old.id(), old.text(), old.wordCount(),
                    old.charCount(), old.createdAt(), status)));
}
```

- `computeIfPresent` یعنی «اگر پیام با این id هست، اتمی عوضش کن؛ اگر نیست، هیچ‌کار نکن». اتمی یعنی اگر دو نخ (thread) هم‌زمان وضعیت یک پیام را عوض کنند، یکی برنده می‌شود و دیگری نتیجه‌ی نهایی را می‌بیند؛ وضعیت نصفه‌نیمه نمی‌ماند.
- چون `Message` غیرقابل تغییر است، یک رکورد **جدید** با همان داده‌ها و فقط وضعیت تازه می‌سازیم و جای قبلی می‌گذاریم.

### ۵-۴) سرویس ۱ — `service/MessageService.java` (تغییر)

```java
// جبران/تایید: وضعیت را به PROCESSED می‌برد
public Optional<Message> markProcessed(Long id) {
    return repository.updateStatus(id, MessageStatus.PROCESSED);
}

// عمل جبرانی: وضعیت را به FAILED می‌برد
public Optional<Message> markFailed(Long id) {
    return repository.updateStatus(id, MessageStatus.FAILED);
}
```

- هر دو فقط یک خط‌اند؛ منطق واقعی در `updateStatus` است. این دو متد اسم‌های واضح دارند تا Listener بداند کدام را صدا بزند.

### ۵-۵) سرویس ۱ — `config/RabbitConfig.java` (تغییر)

دو صف و دو کلید مسیریابی جدید، روی همان Exchange قبلی:

```java
public static final String PROCESSED_QUEUE = "messages.processed.queue";
public static final String PROCESSED_ROUTING_KEY = "message.processed";
public static final String PROCESSING_FAILED_QUEUE = "messages.processing.failed.queue";
public static final String PROCESSING_FAILED_ROUTING_KEY = "message.processing.failed";
```

```java
@Bean
public Queue processedQueue() { return new Queue(PROCESSED_QUEUE, true); }

@Bean
public Queue processingFailedQueue() { return new Queue(PROCESSING_FAILED_QUEUE, true); }

@Bean
public Binding processedBinding() {
    return BindingBuilder.bind(processedQueue()).to(exchange()).with(PROCESSED_ROUTING_KEY);
}

@Bean
public Binding processingFailedBinding() {
    return BindingBuilder.bind(processingFailedQueue()).to(exchange()).with(PROCESSING_FAILED_ROUTING_KEY);
}
```

- همان الگوی درس ۲: صف durable (پارامتر `true` یعنی بعد از ری‌استارت RabbitMQ می‌ماند) و Binding یعنی «رویدادی که routing key آن `message.processed` است، به این صف برود».
- سرویس ۲ هم همین دو صف و Binding را در `RabbitConfig` خودش دارد — مثل درس ۲، هر دو سرویس توپولوژی مشترک را اعلام می‌کنند تا هر کدام که زودتر بالا آمد، صف را بسازد.

### ۵-۶) سرویس ۱ — `listener/SagaStatusListener.java` (فایل جدید — عمل جبرانی اینجاست)

```java
@Component
public class SagaStatusListener {

    private final MessageService messageService;

    public SagaStatusListener(MessageService messageService) {
        this.messageService = messageService;
    }

    // سرویس ۲ می‌گوید پردازش موفق بود → وضعیت PROCESSED
    @RabbitListener(queues = RabbitConfig.PROCESSED_QUEUE)
    public void onMessageProcessed(MessageEvent event) {
        messageService.markProcessed(event.id());
        log.info("پیام {} پردازش شد — وضعیت PROCESSED", event.id());
    }

    // سرویس ۲ می‌گوید پردازش خراب شد → جبران: وضعیت FAILED
    @RabbitListener(queues = RabbitConfig.PROCESSING_FAILED_QUEUE)
    public void onMessageProcessingFailed(MessageEvent event) {
        messageService.markFailed(event.id());
        log.warn("پیام {} پردازش نشد — جبران: وضعیت FAILED", event.id());
    }
}
```

- دو متد، هر کدام روی یک صف گوش می‌دهد (`@RabbitListener`). همان `MessageEvent` درس ۲ دوباره استفاده شده — رویداد جدید نساختیم، چون شناسه‌ی پیام و متن برای هر دو مسیر کافی است.
- نکته‌ی مهم: اگر `markProcessed` یا `markFailed` پیامی را پیدا نکند (مثلاً پیام پاک شده باشد)، `Optional.empty` برمی‌گردد و هیچ خطایی نمی‌دهد — Listener آرام رد می‌شود و RabbitMQ رویداد را دوباره نمی‌فرستد.

### ۵-۷) سرویس ۱ — `Service1Application.java` (تغییر کوچک)

```java
@EnableRabbit   // ← اضافه شد
@SpringBootApplication
public class Service1Application { ... }
```

- تا قبل از ساگا، سرویس ۱ فقط **منتشرکننده** بود (publish) و Listener نداشت، پس `@EnableRabbit` لازم نبود. حالا که Listener دارد، باید Rabbit را فعال کنیم تا `@RabbitListener` کار کند. اگر این خط را یادت برود، Listener اصلاً ساخته نمی‌شود و وضعیت پیام همیشه `CREATED` می‌ماند — بدون هیچ خطایی!

### ۵-۸) سرویس ۲ — `messaging/SagaEventPublisher.java` (فایل جدید)

```java
@Component
public class SagaEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public SagaEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    // بعد از پردازش موفق
    public void publishMessageProcessed(MessageEvent event) {
        rabbitTemplate.convertAndSend(
                RabbitConfig.EXCHANGE, RabbitConfig.PROCESSED_ROUTING_KEY, event);
    }

    // بعد از پردازش ناموفق — این رویداد جبران را در سرویس ۱ روشن می‌کند
    public void publishMessageProcessingFailed(MessageEvent event) {
        rabbitTemplate.convertAndSend(
                RabbitConfig.EXCHANGE, RabbitConfig.PROCESSING_FAILED_ROUTING_KEY, event);
    }
}
```

- همان `RabbitTemplate` و `convertAndSend` درس ۲؛ فقط routing key عوض شده. پیام به JSON تبدیل می‌شود (همان converter درس ۲).

### ۵-۹) سرویس ۲ — `listener/MessageListener.java` (تغییر — قلب ساگا اینجاست)

```java
@RabbitListener(queues = RabbitConfig.CREATED_QUEUE)
public void handleMessageCreated(MessageEvent event) {
    if (isFailureTrigger(event.text())) {
        // مسیر شکست: ذخیره نمی‌کنیم، فقط رویداد خطا می‌فرستیم
        log.warn("پیام {} پردازش نشد (متن شامل fail است) — رویداد خطا می‌فرستیم", event.id());
        sagaEventPublisher.publishMessageProcessingFailed(event);
        return;   // ← مهم: بدون ذخیره برمی‌گردیم
    }

    // مسیر موفق: اول ذخیره، بعد رویداد موفقیت (همان ترتیب درس ۲)
    ReceivedMessage stored = repository.save(new ReceivedMessage(...));
    sagaEventPublisher.publishMessageProcessed(event);
}
```

```java
// محرک دموی شکست — در تولید اینجا یک خطای واقعی است، نه یک کلمه
private boolean isFailureTrigger(String text) {
    return text != null && text.toLowerCase().contains("fail");
}
```

- دو نکته‌ی مهم در مسیر شکست:
  1. **`return` بدون ذخیره** — پیام ناموفق در سرویس ۲ ذخیره نمی‌شود؛ برای همین `/stats` آن را نمی‌شمارد و گزارش سرویس ۳ آن را «پردازش‌نشده» می‌بیند. اگر اینجا ذخیره می‌کردیم، جبران بی‌معنی می‌شد.
  2. **رویداد خطا حتماً فرستاده می‌شود** — اگر فقط ذخیره نمی‌کردیم و رویداد هم نمی‌فرستادیم، سرویس ۱ برای همیشه پیام را `CREATED` می‌دید و هیچ‌وقت نمی‌فهمید پردازش خراب شد. جبران بدون رویداد خطا روشن نمی‌شود.

### ۵-۱۰) سرویس ۳ — `model/Report.java` و `model/MessageDto.java` و `service/ReportService.java` (تغییر)

```java
// MessageDto: فیلد status اضافه شد (String، نه enum —
// سرویس ۳ فقط نام وضعیت را می‌خواهد و enum سرویس ۱ را ندارد)
public record MessageDto(Long id, String text, int wordCount,
                         int charCount, LocalDateTime createdAt, String status) { }
```

- چرا `String` و نه `MessageStatus`؟ چون سرویس ۳ ماژول سرویس ۱ را نمی‌بیند؛ enum مال سرویس ۱ است. Jackson وقتی JSON سرویس ۱ را می‌خواند، نام enum (`"PROCESSED"`) را خودش به String تبدیل می‌کند.

```java
// Report: فیلد جدید
public record Report(long totalMessages, long totalWords, double averageWords,
                     long processedMessages, long failedMessages, // ← جدید
                     boolean inSync, List<MessageDto> messages) { }
```

```java
// ReportService: شمارش پیام‌های FAILED
long failedMessages = messages.stream()
        .filter(m -> "FAILED".equals(m.status()))
        .count();
```

- `failedMessages` از روی وضعیت پیام‌های سرویس ۱ شمرده می‌شود؛ سرویس ۳ هیچ منطق ساگای خودش ندارد — فقط نتیجه‌ی ساگا را نشان می‌دهد. این همان «قدم ۳ تراکنش» است: گزارش.

---

## ۶) تست واقعی — هر دو مسیر، با دستور و خروجی دقیق

سرویس‌ها را مثل درس ۳ بالا آوردیم (اول RabbitMQ، بعد Eureka، بعد Gateway، بعد سه سرویس؛ صبر کردیم تا Gateway مسیرها را بشناسد). هر دو تست از **Gateway** انجام شد، نه مستقیم.

### مسیر (الف) — موفق

```bash
curl -X POST http://localhost:8080/service-1/messages \
  -H "Content-Type: application/json" \
  -d '{"text":"hello saga world"}'
```

خروجی (همان لحظه — هنوز `CREATED` است):

```json
{"id":1,"text":"hello saga world","wordCount":3,"charCount":16,"createdAt":"2026-11-30T11:14:14.171562763","status":"CREATED"}
```

بعد از ۳ ثانیه:

```bash
curl http://localhost:8080/service-1/messages/1
```

```json
{"id":1,"text":"hello saga world","wordCount":3,"charCount":16,"createdAt":"2026-11-30T11:14:14.171562763","status":"PROCESSED"}
```

```bash
curl http://localhost:8080/service-2/stats
```

```json
{"totalMessages":1,"totalWords":3,"averageWords":3.0}
```

```bash
curl http://localhost:8080/service-3/report
```

```json
{"totalMessages":1,"totalWords":3,"averageWords":3.0,"processedMessages":1,"failedMessages":0,"inSync":true,"messages":[{"id":1,"text":"hello saga world","wordCount":3,"charCount":16,"createdAt":"2026-11-30T11:14:14.171562763","status":"PROCESSED"}]}
```

- پیام از `CREATED` به `PROCESSED` رفت، سرویس ۲ آن را شمرد، گزارش همه‌چیز را درست نشان داد و `inSync=true` شد.

### مسیر (ب) — شکست و جبران

```bash
curl -X POST http://localhost:8080/service-1/messages \
  -H "Content-Type: application/json" \
  -d '{"text":"this will fail please"}'
```

خروجی:

```json
{"id":2,"text":"this will fail please","wordCount":4,"charCount":21,"createdAt":"2026-11-30T11:14:20.339298488","status":"CREATED"}
```

بعد از ۳ ثانیه:

```bash
curl http://localhost:8080/service-1/messages/2
```

```json
{"id":2,"text":"this will fail please","wordCount":4,"charCount":21,"createdAt":"2026-11-30T11:14:20.339298488","status":"FAILED"}
```

```bash
curl http://localhost:8080/service-2/stats
```

```json
{"totalMessages":1,"totalWords":3,"averageWords":3.0}
```

- سرویس ۲ هنوز `totalMessages=1` است — پیام ناموفق **شمرده نشد** و در `/received` هم فقط پیام ۱ هست؛ پیام ۲ اصلاً ذخیره نشده.

```bash
curl http://localhost:8080/service-3/report
```

```json
{"totalMessages":2,"totalWords":7,"averageWords":3.5,"processedMessages":1,"failedMessages":1,"inSync":false,"messages":[{"id":1,"text":"hello saga world","wordCount":3,"charCount":16,"createdAt":"2026-11-30T11:14:14.171562763","status":"PROCESSED"},{"id":2,"text":"this will fail please","wordCount":4,"charCount":21,"createdAt":"2026-11-30T11:14:20.339298488","status":"FAILED"}]}
```

- `failedMessages=1` شد و `inSync=false` — که درست است؛ پیام ۲ در سرویس ۱ هست ولی در سرویس ۲ نیست.

### لاگ‌ها هم مسیر را تایید می‌کنند

سرویس ۲ (وقتی `fail` را دید):

```
پیام 2 پردازش نشد (متن شامل fail است) — رویداد خطا می‌فرستیم
```

سرویس ۱ (وقتی رویدادها رسیدند):

```
پیام 1 پردازش شد — وضعیت PROCESSED
پیام 2 پردازش نشد — جبران: وضعیت FAILED
```

و بعد از تست، هر سه صف RabbitMQ خالی بودند (`messages.created.queue=0`، `messages.processed.queue=0`، `messages.processing.failed.queue=0`) — همه‌ی رویدادها مصرف شدند و چیزی گیر نکرده.

---

## ۷) نکته‌هایی که باید صادقانه بدانی

1. **`inSync=false` بعد از یک شکست، باگ نیست — درست است.** تعریف `inSync` همان درس ۳ است: «تعداد پیام‌های سرویس ۱ برابر تعداد پیام‌های سرویس ۲». پیام ناموفق در سرویس ۲ نیست، پس این تساوی برای همیشه به‌هم می‌خورد و `inSync` دیگر `true` نمی‌شود. این یعنی گزارش دارد **راست** می‌گوید: «یک پیام هست که پردازش نشده». اگر بخواهیم `inSync` یعنی «سیستم سالم است»، باید تعریفش را عوض کنیم (مثلاً `totalMessages == processedMessages + failedMessages`) — ولی فعلاً همان تعریف درس ۳ را نگه داشتیم.

2. **بین POST و PROCESSED یک فاصله‌ی کوتاه هست.** همان لحظه‌ی POST، وضعیت `CREATED` است؛ سرویس ۲ حدود نیم ثانیه بعد پردازش می‌کند و رویداد موفقیت را می‌فرستد. اگر درست بعد از POST گزارش بگیری، پیام را `CREATED` می‌بینی. این eventual consistency است، نه باگ — در تست ما ۳ ثانیه صبر کردیم.

3. **اگر سرویس ۲ پایین باشد، پیام در `CREATED` می‌ماند.** رویداد `message.created` در صف RabbitMQ می‌ماند تا سرویس ۲ بالا بیاید و آن را بگیرد؛ پیام گم نمی‌شود. پس `CREATED` یعنی «منتظر پردازش» و این حالت می‌تواند مدتی طول بکشد.

4. **جبران ما «علامت زدن» است، نه «برگرداندن».** پیام ناموفق از سرویس ۱ **حذف نمی‌شود**؛ فقط `FAILED` می‌شود و سابقه‌اش می‌ماند. در یک ساگای واقعی (مثلاً خرید)، جبران گاهی یک کار واقعی است — مثل برگرداندن پول. اینجا تنها اثر جانبی، خود پیام است و علامت `FAILED` همان جبران است.

5. **تلاش مجدد (retry) نداریم.** اگر سرویس ۲ یک بار خطا بدهد، همان یک بار جبران می‌شود؛ دوباره تلاش نمی‌کنیم. در سیستم واقعی معمولاً اول چند بار retry می‌کنند و بعد جبران می‌کنند. این را بعداً می‌توانیم اضافه کنیم.

6. **همه‌ی داده‌ها هنوز در حافظه‌اند.** مثل درس ۱ تا ۳، با ری‌استارت سرویس‌ها همه‌ی پیام‌ها و وضعیت‌ها پاک می‌شوند. ساگا روی حافظه‌ی موقت سوار است؛ وقتی دیتابیس واقعی اضافه شد، همین منطق روی آن می‌نشیند.

7. **Gateway و سرویس ۳ اولش خطا دادند (موقتی).** درست بعد از بالا آمدن، Gateway چند بار `503 No servers available` داد و سرویس ۳ یک بار `500` — چون هنوز رجیستری Eureka را نگرفته بودند. بعد از حدود ۴۰ ثانیه همه‌چیز درست شد. همان تاخیر کش درس ۳ است؛ اگر دیدی، صبر کن و دوباره بزن.

---

## ۸) فایل‌های این درس — چه اضافه شد، چه عوض شد

**سرویس ۱:**
- جدید: `model/MessageStatus.java` — سه وضعیت.
- جدید: `listener/SagaStatusListener.java` — گوش دادن به `message.processed` و `message.processing.failed` و جبران.
- تغییر: `model/Message.java` — فیلد `status`.
- تغییر: `repository/MessageRepository.java` — ذخیره با `CREATED` و `updateStatus` اتمی.
- تغییر: `service/MessageService.java` — `markProcessed` و `markFailed`.
- تغییر: `config/RabbitConfig.java` — دو صف و دو Binding جدید.
- تغییر: `Service1Application.java` — `@EnableRabbit` اضافه شد.

**سرویس ۲:**
- جدید: `messaging/SagaEventPublisher.java` — انتشار دو رویداد جدید.
- تغییر: `listener/MessageListener.java` — محرک `fail`، مسیر شکست بدون ذخیره، انتشار رویداد موفقیت بعد از ذخیره.
- تغییر: `config/RabbitConfig.java` — همان دو صف و Binding (آینه‌ی سرویس ۱).

**سرویس ۳:**
- تغییر: `model/MessageDto.java` — فیلد `status` (String).
- تغییر: `model/Report.java` — فیلد `failedMessages`.
- تغییر: `service/ReportService.java` — شمارش `failedMessages`.

**Gateway و Parent pom:** هیچ تغییری — مسیر گزارش از قبل بود و ماژول جدیدی لازم نبود.

---

## ۹) قدم بعد

ساگا کامل شد؛ سه سرویس حالا یک تراکنش توزیع‌شده‌ی واقعی دارند. قدم بعدی طبق نقشه، **Vault + JWT** است — ورود با توکن که بین سرویس‌ها شناخته شود. بعد از آن رابط Angular و در آخر Kubernetes.

---

*ساخته و تست شده به‌صورت محلی در ۲۰۲۶-۱۱-۳۰ — هنوز پوش نشده؛ با «پوش کن» می‌رود روی گیت‌هاب.*
