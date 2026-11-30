# درس ۳ — سرویس ۳ + REST هم‌زمان (گزارش از سرویس ۱ و ۲)

> وضعیت: ساخته و سرتاسر تست شده (۳۰ نوامبر ۲۰۲۶). تست واقعی: ۲ پیام از گیت‌وی رفت؛
> گزارش: totalMessages=2، totalWords=7، averageWords=3.5، processedMessages=2،
> inSync=true؛ آمار سرویس ۲ هم همان اعداد را داد؛ Eureka هر چهار سرویس را نشان داد.
> هنوز پوش نشده — منتظر یک کلمه توست.

## ۱. ایده در یک جمله

سرویس ۳ خودش چیزی ذخیره نمی‌کند؛ وقتی `GET /report` می‌آید، با **REST** از سرویس ۱
لیست پیام‌ها را می‌گیرد، از سرویس ۲ آمار را می‌گیرد، و هر دو را ترکیب می‌کند و گزارش
می‌سازد. این تماس **هم‌زمان (sync)** است: تا جواب سرویس ۱ نیاید، سراغ سرویس ۲ نمی‌رویم،
و تا هر دو جواب نیایند، گزارش برنمی‌گردد.

قیاس: درس ۲ اداره پست بود (پیام را می‌گذاری و می‌روی)؛ این درس **تلفن** است —
زنگ می‌زنی و پشت خط می‌مانی تا جواب بدهند. اگر طرف جواب ندهد، تو هم معطل می‌مانی.

## ۲. چی اضافه شد (۹ فایل جدید + ۳ تغییر)

```
service-3/                          ← ماژول جدید، پورت 8083
├── pom.xml
└── src/main/java/com/vahid/microservices/service3/
    ├── Service3Application.java    ← @EnableDiscoveryClient
    ├── config/RestTemplateConfig.java  ← یک RestTemplate برای کل سرویس
    ├── client/ServiceClient.java   ← آدرس را از Eureka می‌گیرد + GET می‌زند
    ├── model/MessageDto.java       ← شکل پیام سرویس ۱ (کپی قرارداد)
    ├── model/ServiceStats.java     ← شکل آمار سرویس ۲ (کپی قرارداد)
    ├── model/Report.java           ← گزارش نهایی + inSync
    ├── service/ReportService.java  ← دو تماس + ترکیب
    └── controller/ReportController.java  ← GET /report

pom.xml (پدر)                                   ← <module>service-3</module>
api-gateway/src/main/resources/application.yml  ← روت service-3 اضافه شد
README.md                                       ← جدول ماژول‌ها + ترتیب اجرا + تست
```

## ۳. ServiceClient — قلب درس: آدرس را از Eureka بگیر، نه هاردکد

```java
List<ServiceInstance> instances = discoveryClient.getInstances("service-1");
```

`DiscoveryClient` همان چیزی است که Eureka در اختیارت می‌گذارد: «سرویس ۱ الان کجاست؟»
گیت‌وی همین کار را با `lb://service-1` انجام می‌دهد؛ اینجا خودمان انجامش می‌دهیم تا
مکانیزم دیده شود. اگر سرویس در Eureka نباشد، به‌جای `NullPointerException` یک
`IllegalStateException` با پیام روشن می‌دهیم: «سرویس service-1 در Eureka پیدا نشد».

```java
restTemplate.getForObject(baseUrl + "/messages", MessageDto[].class)
```

`RestTemplate` کلاینت HTTP ساده است: GET می‌زند و JSON جواب را به آرایه
`MessageDto` تبدیل می‌کند. چرا آرایه و نه `List`؟ چون به‌خاطر type erasure جاوا،
`List<MessageDto>.class` وجود ندارد؛ آرایه راه ساده آن است، بعد با `Arrays.asList`
به لیست تبدیلش می‌کنیم.

**چرا `MessageDto` و `ServiceStats` را دوباره تعریف کردیم؟** همان قانون درس ۲:
سرویس‌ها کد مشترک ندارند، فقط روی **قرارداد** توافق دارند — شکل JSON. اگر سرویس ۱
فیلدی را عوض کند، این DTO باید عوض شود، وگرنه Jackson آن فیلد را خالی می‌گذارد.

## ۴. ReportService — ترکیب، و درس inSync

```java
List<MessageDto> messages = serviceClient.getMessages();   // اول سرویس ۱
ServiceStats stats = serviceClient.getStats();             // بعد سرویس ۲
```

ترتیب مهم است: تماس دوم **بعد** از تمام‌شدن تماس اول شروع می‌شود. اگر سرویس ۲ کند
باشد، کل گزارش کند می‌شود؛ اگر سرویس ۲ خاموش باشد، کل گزارش خطا می‌دهد. این قیمت
ارتباط هم‌زمان است — در برابر درس ۲ که سرویس ۱ اصلاً منتظر سرویس ۲ نمی‌ماند.

```java
boolean inSync = totalMessages == processedMessages;
```

`totalMessages` از سرویس ۱ می‌آید (پیام‌های ساخته‌شده)، `processedMessages` از آمار
سرویس ۲ (پیام‌های رسیده از صف). اگر تازه POST زده باشی و RabbitMQ هنوز پیام را
نرسانده باشد، `inSync=false` می‌بینی — چند ثانیه بعد دوباره بزن، `true` می‌شود.
به این می‌گویند **سازگاری نهایی (eventual consistency)**: دو سرویس همیشه در یک
لحظه برابر نیستند، ولی در نهایت برابر می‌شوند.

## ۵. اجرا (روی کامپیوتر خودت)

اول RabbitMQ، بعد به ترتیب (هر کدام یک ترمینال جدا): eureka، gateway،
service-1، service-2، service-3 — هر کدام `mvn spring-boot:run` در پوشه خودش.

## ۶. تست

```bash
# یک پیام بساز (از گیت‌وی)
curl -X POST http://localhost:8080/service-1/messages -H "Content-Type: application/json" -d "{\"text\": \"hello microservices world\"}"

# چند ثانیه صبر کن تا RabbitMQ پیام را به سرویس ۲ برساند، بعد:
curl http://localhost:8080/service-3/report
```

جواب مورد انتظار (بعد از یک پیام): `totalMessages: 1`، `processedMessages: 1`،
`inSync: true`، و پیام در لیست `messages`. اگر بلافاصله بعد از POST بزنی، ممکن است
`processedMessages: 0` و `inSync: false` ببینی — این باگ نیست، همان سازگاری نهایی است.

## ۷. هنوز نفرستادی

`docker --version` و `java -version` و Community یا Ultimate بودن IntelliJ — برای
RabbitMQ و اجرای سرویس‌ها روی کامپیوتر خودت لازم است (از درس ۲ مانده).

## ۸. قدم بعد

سه سرویس کامل شد — حالا **Saga** (تراکنش توزیع‌شده بین سرویس‌ها) یا **Vault + JWT**
(لاگین و توکن مشترک بین سرویس‌ها)؟ هر دو به سه سرویس نیاز داشتند و حالا آماده‌اند.
