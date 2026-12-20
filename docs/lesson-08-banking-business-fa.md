# درس ۸ — بیزینس بانکی و فروشگاه

در این درس بیزینس پیام‌های درس‌های قبل حذف شد و یک بیزینس واقعی‌تر آمد:
حساب بانکی، انبار و موجودی، سفارش و درگاه پرداخت الکی.
هدف این است که Saga و دیتابیس و Redis و Outbox و Idempotency و Resilience و
مالتی‌ترد روی یک سناریوی واقعی دیده شوند، نه روی مثال جدا.

## سرویس‌ها

| سرویس | پورت | کارش | دیتابیس |
|---|---|---|---|
| eureka-server | 8761 | رجیستری | ندارد |
| api-gateway | 8080 | ورودی API، چک توکن، Rate Limit با Redis | ندارد |
| account-service | 8081 | حساب بانکی، موجودی پول، دفتر تراکنش | account_db |
| inventory-service | 8082 | کالا، قیمت، موجودی، رزرو | inventory_db |
| order-service | 8083 | سفارش، شروع Saga، Outbox، داشبورد | order_db |
| auth-service (UAA) | 8084 | لاگین مرکزی SSO | ندارد |
| payment-service | 8085 | درگاه پرداخت الکی، کم‌کردن پول از حساب | payment_db |
| frontend (Angular) | 4200 | داشبورد بانکی | ندارد |

زیرساخت: PostgreSQL روی 5432، Redis روی 6379، RabbitMQ روی 5672 و 15672، Vault روی 8200.
هر سرویس دیتابیس خودش را دارد؛ هیچ سرویسی جدول سرویس دیگر را نمی‌خواند.
ارتباط بین سرویس‌ها فقط با REST و رویداد RabbitMQ است.

داده‌ی شروع از Flyway می‌آید. چند کاربر داریم و هر کاربر چند حساب بانکی دارد که
یکی از آن‌ها حساب پیش‌فرض پرداخت است:

| کاربر | حساب | موجودی (تومان) | پیش‌فرض |
|---|---|---|---|
| vahid | IR-1001 | 5,000,000 | بله |
| vahid | IR-1002 | 200,000 | نه |
| vahid | IR-1003 | 750,000 | نه |
| sara | IR-2001 | 200,000 | بله |
| sara | IR-2002 | 1,500,000 | نه |
| ali | IR-3001 | 800,000 | بله |
| ali | IR-3002 | 50,000 | نه |
| ali | IR-3003 | 2,000,000 | نه |

هر سه کاربر در UAA هم هستند و رمز هر سه 1234 است.
کالاها: لپ‌تاپ 450,000 تومان با موجودی 10، ماوس 25,000 با موجودی 50،
کیبورد 75,000 با موجودی 30 و مانیتور 300,000 با موجودی 5.

اصل مهم این طراحی: شماره حساب در سفارش نیست. سفارش فقط کالا و تعداد و مبلغ و
صاحب سفارش (username از توکن JWT) را نگه می‌دارد. انتخاب حساب کار مرحله‌ی پرداخت
است: payment-service هنگام پرداخت حساب پیش‌فرض صاحب سفارش را از account-service
می‌گیرد و پول از همان کم می‌شود. داشبورد هم فقط حساب‌های کاربر لاگین‌کرده را
نشان می‌دهد و حساب پیش‌فرض مشخص است.

## سناریوی اصلی، قدم به قدم

کاربر در Angular فقط کالا و تعداد را انتخاب می‌کند و «ثبت سفارش و پرداخت» را می‌زند؛
در فرم سفارش انتخاب حساب نیست.

قدم ۱ — ثبت سفارش در order-service:
صاحب سفارش از توکن JWT خوانده می‌شود، نه از بدنه‌ی درخواست.
قیمت کالا با REST از inventory-service خوانده می‌شود.
سفارش با وضعیت PENDING در دیتابیس order_db ذخیره می‌شود و رویداد `order.created`
در همان تراکنش دیتابیس در جدول outbox_events نوشته می‌شود. به این می‌گویند Outbox Pattern:
یا سفارش و رویدادش هر دو ذخیره می‌شوند یا هیچ‌کدام. بعد OutboxRelay هر ثانیه
رویدادهای نفرستاده را به RabbitMQ می‌فرستد و علامت sent می‌زند.

قدم ۲ — رزرو موجودی در inventory-service:
رویداد `order.created` می‌رسد. ردیف کالا قفل می‌شود، موجودی چک می‌شود و اگر کافی بود،
از availableStock کم و به reservedStock اضافه می‌شود و یک رزرو با وضعیت RESERVED ساخته می‌شود.
بعد رویداد `stock.reserved` منتشر می‌شود. اگر موجودی کافی نبود، رویداد
`stock.reservation.failed` می‌رود و سفارش FAILED می‌شود؛ اصلاً به پرداخت نمی‌رسیم.

قدم ۳ — پرداخت در payment-service:
رویداد `stock.reserved` می‌رسد و یک پرداخت ساخته می‌شود. در رویداد شماره حساب نیست،
فقط username صاحب سفارش است.
درگاه الکی یک سقف دارد: مبلغ بالاتر از 900,000 تومان رد می‌شود.
وگرنه payment-service اول با توکن داخلی Client Credentials از UAA
(کلاینت internal-service) حساب پیش‌فرض صاحب سفارش را از account-service می‌گیرد
(`GET /accounts/by-username/{username}/default`) و بعد به همان حساب درخواست debit می‌زند.
شماره حسابی که پول از آن کم شده در جدول payments ثبت می‌شود.
در account-service ردیف حساب قفل می‌شود، موجودی چک می‌شود، پول کم می‌شود و
یک ردیف در دفتر تراکنش با کلید یکتای `payment-{orderId}` ثبت می‌شود.
نتیجه با Outbox منتشر می‌شود: `payment.completed` یا `payment.failed`.

قدم ۴ — قطعی شدن یا جبران:
اگر `payment.completed` آمد، order-service سفارش را CONFIRMED می‌کند و
inventory-service رزرو را قطعی می‌کند؛ یعنی reservedStock کم می‌شود و کالا فروخته شده است.
اگر `payment.failed` آمد، order-service سفارش را FAILED می‌کند و
inventory-service رزرو را آزاد می‌کند؛ موجودی برمی‌گردد به availableStock.
همین آزاد کردن رزرو، جبران Saga است.

## Idempotency کجاست و چرا

سه جا:

۱. ثبت سفارش: Angular هدر `Idempotency-Key` می‌فرستد و ستون idempotency_key در جدول orders یکتاست.
دوبار کلیک یا تکرار درخواست، همان سفارش قبلی را برمی‌گرداند و سفارش دوم ساخته نمی‌شود.

۲. پرداخت و کم‌کردن پول: کلید پرداخت `payment-{orderId}` است و در دفتر تراکنش حساب هم
همین کلید یکتاست. اگر رویداد دوبار برسد یا درخواست debit تکرار شود، پول دوبار کم نمی‌شود.

۳. مصرف‌کننده‌های RabbitMQ: هر رویداد یک eventId دارد و هر سرویس رویدادهای مصرف‌شده را
در جدول processed_events نگه می‌دارد. تحویل دوباره‌ی همان رویداد نادیده گرفته می‌شود.
RabbitMQ تحویل «حداقل یک بار» می‌دهد، پس مصرف‌کننده باید برای تکراری آماده باشد.

## Redis کجاست و چرا

دو جا:

۱. کش کالا در inventory-service: لیست کالا و هر کالا با `@Cacheable` در Redis کش می‌شود،
با عمر ۶۰ ثانیه. هر رزرو و آزادسازی و قطعی شدن موجودی، کش را با `@CacheEvict` باطل می‌کند.
اگر Redis خوابیده باشد، خطای کش فقط لاگ می‌شود و خواندن از دیتابیس ادامه پیدا می‌کند.

۲. Rate Limit در گیت‌وی: فیلتر RequestRateLimiter شمارش درخواست هر کاربر را در Redis نگه می‌دارد.
سقف فعلی: شارژ ۵۰ درخواست در ثانیه و جهش تا ۱۰۰؛ درخواست اضافه جواب 429 می‌گیرد.
کلید شمارش اسم کاربری داخل توکن است، وگرنه IP.

## Resilience کجاست

تماس‌های REST هم‌زمان با Resilience4j محافظت می‌شوند:
order-service هنگام خواندن قیمت و داشبورد، و payment-service هنگام debit حساب.

- Retry: تا ۳ تلاش با فاصله‌ی ۳۰۰ میلی‌ثانیه برای خطای گذرا.
- CircuitBreaker: اگر نیمی از ۱۰ تماس آخر شکست خورد، مدار ۱۰ ثانیه قطع می‌شود
  و تماس‌ها سریع و کنترل‌شده رد می‌شوند، به‌جای اینکه همه منتظر سرویس خوابیده بمانند.
- Bulkhead: حداکثر ۱۰ تماس هم‌زمان؛ تماس اضافه صف نمی‌شود و Threadها گیر نمی‌کنند.
- Timeout: اتصال ۲ ثانیه و خواندن جواب ۳ ثانیه.

تست خرابی (Chaos): payment-service را بخوابان و سفارش ثبت کن؛ سفارش PENDING می‌ماند
و رویداد در صف می‌نشیند. وقتی payment-service برگردد، همان رویداد پردازش می‌شود.
inventory-service را بخوابان و سفارش ثبت کن؛ جواب کنترل‌شده‌ی 503 می‌گیری
و سفارشی ساخته نمی‌شود. وضعیت مدارها در `/actuator/circuitbreakers` هر سرویس دیده می‌شود.

## مالتی‌ترد کجاست

- Virtual Threads در همه‌ی سرویس‌های servlet روشن است:
  `spring.threads.virtual.enabled: true`. هر درخواست روی یک Virtual Thread جدا اجرا می‌شود.
- داشبورد order-service حساب‌ها و کالاها را موازی با CompletableFuture می‌خواند.
- مصرف‌کننده‌های RabbitMQ با concurrency بین ۳ تا ۵ هم‌زمان پیام می‌گیرند.
- قفل ردیف در حساب و کالا جلوی خراب شدن داده در کار هم‌زمان را می‌گیرد:
  تست `InventoryConcurrencyTest` ده سفارش هم‌زمان برای موجودی ۵ می‌فرستد
  و دقیقاً ۵ رزرو موفق می‌شود.

## اجرا روی کامپیوتر وحید — همه‌ی داده‌ها روی درایو D

درایو C پر است؛ داده‌ی Docker و دیتابیس و Redis و RabbitMQ و Vault همه روی D می‌مانند.
Docker Desktop از قبل طوری نصب شده که داده‌اش روی D است.
کانتینرها را این‌طور بالا بیاور؛ حجم هر کدام زیر `D:\docker-data` است:

```powershell
mkdir D:\docker-data\postgres, D:\docker-data\redis, D:\docker-data\rabbitmq, D:\docker-data\vault -Force

docker run -d --name bank-postgres -p 5432:5432 `
  -e POSTGRES_USER=bank -e POSTGRES_PASSWORD=bank `
  -v D:\docker-data\postgres:/var/lib/postgresql/data postgres:16

docker run -d --name bank-redis -p 6379:6379 `
  -v D:\docker-data\redis:/data redis:7 redis-server --appendonly yes

docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 `
  -v D:\docker-data\rabbitmq:/var/lib/rabbitmq rabbitmq:3-management

docker run -d --name vault -p 8200:8200 `
  -e VAULT_DEV_ROOT_TOKEN_ID=root -e VAULT_DEV_LISTEN_ADDRESS=0.0.0.0:8200 `
  -v D:\docker-data\vault:/vault/data hashicorp/vault server -dev
```

دیتابیس‌های هر سرویس را یک بار بساز:

```powershell
docker exec bank-postgres psql -U bank -c "create database account_db"
docker exec bank-postgres psql -U bank -c "create database inventory_db"
docker exec bank-postgres psql -U bank -c "create database order_db"
docker exec bank-postgres psql -U bank -c "create database payment_db"
```

کلید UAA را داخل Vault بگذار، در Git Bash داخل پوشه‌ی پروژه:

```bash
bash scripts/seed-vault.sh
```

بیلد و اجرا. در هر پنجره‌ی PowerShell اول JAVA_HOME را روی JDK 21 درایو D بگذار:

```powershell
$env:JAVA_HOME = "D:\tools\jdk-21.0.13.1+2"
$env:Path = "$env:JAVA_HOME\bin;D:\tools\apache-maven-3.9.9\bin;$env:Path"
cd D:\projects\microservices-learning
mvn package -DskipTests
```

بعد هر سرویس در پنجره‌ی جدا، به این ترتیب: eureka-server، auth-service،
api-gateway، account-service، inventory-service، order-service، payment-service.
برای هر کدام:

```powershell
& "$env:JAVA_HOME\bin\java.exe" -jar <module>\target\<module>-0.0.1-SNAPSHOT.jar
```

تنظیمات پیش‌فرض برای همین اجرا درست است: دیتابیس localhost:5432 با کاربر و رمز bank،
Redis روی localhost:6379، RabbitMQ روی localhost:5672 و issuer روی http://localhost:8084.
اگر آدرسی فرق کرد، با متغیر محیطی عوض می‌شود: DB_URL و DB_USER و DB_PASSWORD و
REDIS_HOST و RABBITMQ_HOST و ISSUER_URI و EUREKA_URL و INTERNAL_CLIENT_SECRET.

رابط Angular:

```powershell
cd D:\projects\microservices-learning\frontend
npm.cmd install
npm.cmd start
```

بعد http://localhost:4200 را باز کن؛ مستقیم می‌روی به لاگین UAA.
نام کاربری vahid و رمز 1234. کاربران sara و ali هم با رمز 1234 هستند.

نکته‌ی دیتابیس: اسکیما و داده‌ی شروع در همان اسکریپت‌های V1 هر سرویس است.
اگر دیتابیس‌ها قبلاً با نسخه‌ی قبلی V1 ساخته شده باشند، Flyway به‌خاطر عوض شدن
اسکریپت خطای checksum می‌دهد و سرویس بالا نمی‌آید. راه درست این است که
دیتابیس‌های account_db و order_db و payment_db را پاک و دوباره بسازی
(داده‌ی تستی قبلی از دست می‌رود) و سرویس‌ها را دوباره اجرا کنی تا Flyway
اسکیما و داده‌ی شروع جدید را بسازد. inventory_db عوض نشده و لازم نیست پاک شود.

## تست‌هایی که باید با دست ببینی

۱. سفارش موفق: یک ماوس بخر. وضعیت سفارش CONFIRMED می‌شود، موجودی حساب 25,000 کم می‌شود،
موجودی ماوس یکی کم می‌شود و در تراکنش‌ها یک DEBIT می‌بینی.

۲. شکست درگاه و جبران: سه لپ‌تاپ بخر؛ مبلغ 1,350,000 از سقف درگاه بیشتر است.
سفارش FAILED می‌شود، پولی کم نمی‌شود و موجودی لپ‌تاپ برمی‌گردد.

۳. موجودی ناکافی: شش مانیتور بخر؛ موجودی ۵ است. سفارش FAILED می‌شود
و اصلاً پرداختی ساخته نمی‌شود.

۴. موجودی حساب ناکافی: با کاربر sara لاگین کن؛ حساب پیش‌فرض او 200,000 تومان دارد.
یک لپ‌تاپ 450,000 تومانی بخر. پرداخت FAILED می‌شود، پولی کم نمی‌شود
و رزرو موجودی آزاد می‌شود. (حساب دوم سارا 1,500,000 دارد ولی پیش‌فرض نیست،
پس پرداخت از آن انجام نمی‌شود.)

## محدودیت‌های شناخته‌شده

- کاربر و کلاینت‌های UAA در حافظه‌اند و راز کلاینت داخلی مقدار پیش‌فرض آموزشی دارد؛
  در پروداکشن از Vault می‌آید.
- Vault در حالت dev است و داده‌اش با ری‌استارت کانتینر از دست می‌رود؛ seed را دوباره اجرا کن.
- دیتابیس‌ها داخل یک کانتینر PostgreSQL هستند ولی هر سرویس دیتابیس جدا دارد؛
  در پروداکشن هر سرویس نمونه‌ی جدا می‌گیرد.
- Docker Compose و Kubernetes هنوز نیامده‌اند؛ این مرحله هنوز توسعه است.
