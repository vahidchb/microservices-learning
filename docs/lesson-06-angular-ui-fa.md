# درس ۶ — رابط Angular: لاگین، پیام‌ها و گزارش، همه از راه گیت‌وی

> **وضعیت: پوش شده روی گیت‌هاب (کامیت `5c97a99`).**

> **به‌روزرسانی درس ۷:** فرم لاگین این درس حذف شده است — لاگین حالا مرکزی و در UAA انجام می‌شود (SSO) و Angular فقط دکمه‌ی «ورود با SSO» و صفحه‌ی برگشت `/callback` دارد. برای بخش لاگین، `docs/lesson-07-uaa-sso-fa.md` را بخوان؛ بقیه‌ی این درس (پیام‌ها، گزارش، CORS) سر جایش است.

> این درس را بعد از درس ۵ (Vault + JWT) بخوان؛ رابط کاربری روی همان گیت‌وی و همان توکن سوار می‌شود و هیچ منطق سرویس‌ها را عوض نمی‌کند — فقط یک «صورت» برای سیستم می‌سازد که با چشم می‌بینی‌اش.

---

## ۱) Angular اینجا چه کار می‌کند؟

تا درس ۵ همه‌چیز با `curl` بود: توکن را با دست می‌گرفتی، در هدر می‌گذاشتی، JSON را در ترمینال می‌خواندی. حالا همان کارها را یک صفحه‌ی وب انجام می‌دهد:

| کاری که با curl می‌کردی | کاری که Angular می‌کند |
|---|---|
| `POST /auth/login` و کپی توکن | فرم لاگین — توکن را خودش می‌گیرد و در `localStorage` ذخیره می‌کند |
| `curl -H "Authorization: Bearer ..."` | **اینترسپتور** — توکن را خودش به همه‌ی درخواست‌ها اضافه می‌کند |
| `curl /service-1/messages` و خواندن JSON | لیست پیام‌ها با برچسب وضعیت (ساخته شده / پردازش شده / ناموفق) |
| `curl /service-3/report` | کارت‌های آماری (تعداد پیام، پردازش‌شده، ناموفق، همگام یا نه) |

**Angular چیست؟** یک فریم‌ورک فرانت‌اند از گوگل (TypeScript). ایده‌ی اصلی‌اش این است که صفحه را به **کامپوننت**‌های کوچک بشکنی — هر کامپوننت یک تکه‌ی مستقل از صفحه است (فرم لاگین، لیست پیام‌ها، گزارش) با سه فایل خودش: `ts.` (منطق)، `html.` (قالب)، `css.` (استایل). منطق مشترک (مثل صحبت با API) در **سرویس**‌ها می‌رود، نه در کامپوننت‌ها — همان قانون «هر چیز یک کار» که در بک‌اند هم داشتیم.

قیاس: اگر بک‌اند ما یک رستوران است (سرویس‌ها = آشپزخانه، گیت‌وی = در ورودی)، Angular «سالن غذاخوری» است — مشتری (کاربر) آنجا می‌نشیند، سفارش می‌دهد و غذا را می‌بیند؛ ولی غذا هنوز در آشپزخانه پخته می‌شود.

---

## ۲) جریان توکن — از لاگین تا گیت‌وی

```
   مرورگر (Angular :4200)
   ┌─────────────────────────────────────────────┐
   │  فرم لاگین → AuthService.login()             │
   │        │                                    │
   │        ▼                                    │
   │  POST /auth/login ──────────────┐            │
   │        │                        │            │
   │        ▼                        ▼            │
   │  توکن در localStorage ◄── JWT (درس ۵)        │
   │        │                                    │
   │  هر درخواست بعدی:                           │
   │  اینترسپتور هدر Authorization را اضافه می‌کند│
   │  Authorization: Bearer <token>              │
   └────────┬────────────────────────────────────┘
            │
            ▼
   ┌──────────────────────┐
   │  api-gateway :8080   │  JwtAuthFilter (درس ۵)
   │  امضا + انقضا را چک می‌کند
   │  سالم → به سرویس می‌رسد
   │  خراب/نباشد → 401
   └──────────────────────┘
```

سه نکته‌ی مهم این جریان:

1. **توکن فقط در `localStorage` است.** مرورگر آن را حتی بعد از بستن تب نگه می‌دارد؛ پس با رفرش صفحه لازم نیست دوباره لاگین کنی (تا وقتی توکن منقضی نشده — یک ساعت). این همان چیزی است که `curl` با دست انجام می‌داد، فقط خودکار شده.
2. **اینترسپتور یعنی «یک‌بار بنویس، همه‌جا اجرا شو».** به‌جای اینکه هر کامپوننت جدا جدا هدر `Authorization` بگذارد، یک تابع (اینترسپتور) روی همه‌ی درخواست‌های `HttpClient` سوار می‌شود و توکن را اضافه می‌کند. اگر فردا اسم هدر عوض شد، فقط یک فایل عوض می‌شود.
3. **401 یعنی «برگرد به لاگین».** اگر گیت‌وی توکن را رد کند (منقضی شده یا دست‌کاری شده)، اینترسپتور توکن را پاک می‌کند و صفحه‌ی لاگین با پیام «نشست تمام شد — دوباره لاگین کن» نشان داده می‌شود. کاربر لازم نیست بفهمد 401 چیست.

---

## ۳) CORS — چرا مرورگر جلوی درخواست را می‌گرفت؟

این مهم‌ترین نکته‌ی فنی این درس است، چون با `curl` هرگز نمی‌دیدی‌اش.

**مرورگر یک قانون امنیتی دارد به اسم Same-Origin Policy:** یک صفحه که از `http://localhost:4200` آمده، نمی‌تواند همین‌طوری به `http://localhost:8080` درخواست بفرستد — چون «مبدا» (origin) فرق می‌کند: پورت فرق کرده، پس از نظر مرورگر دو سایت جدا هستند. `curl` این قانون را ندارد (ترمینال مرورگر نیست)، برای همین همه‌ی تست‌های درس ۵ با `curl` کار می‌کرد ولی همان درخواست‌ها از Angular رد می‌شدند.

راه‌حل اسمش **CORS** است: سرور (گیت‌وی) باید در جوابش بگوید «من قبول می‌کنم که صفحه‌ی `localhost:4200` با من حرف بزند». مرورگر قبل از درخواست اصلی، اول یک درخواست **preflight** (از نوع `OPTIONS`، بدون توکن) می‌فرستد و می‌پرسد «اجازه هست؟»؛ اگر سرور هدر `Access-Control-Allow-Origin: http://localhost:4200` را برگرداند، مرورگر درخواست اصلی را می‌فرستد. اگر نه، درخواست را دور می‌اندازد — حتی اگر سرور 200 داده باشد.

ما CORS را در **گیت‌وی** تنظیم کردیم، نه در Angular. دو دلیل:

1. **CORS کار سرور است، نه کلاینت.** مرورگر به حرف سرور گوش می‌دهد، نه به حرف صفحه. تنظیم آن در Angular ممکن نیست (صفحه نمی‌تواند به خودش اجازه بدهد).
2. **پایدار است.** اگر به‌جای آن از «پراکسیِ سرور توسعه» (proxy.conf.json) استفاده می‌کردیم، فقط موقع `ng serve` کار می‌کرد؛ به‌محض اینکه خروجی `ng build` را جای دیگری سرو کنی، پراکسی نیست و CORS دوباره برمی‌گشت. با تنظیم در گیت‌وی، برنامه‌ی ساخته‌شده از هر جایی که سرو شود کار می‌کند.

**دو تغییر کوچک در گیت‌وی:**

الف) در `application.yml` (تنظیم استاندارد Spring Cloud Gateway):

```yaml
spring:
  cloud:
    gateway:
      globalcors:
        cors-configurations:
          '[/**]':
            allowedOrigins:
              - "http://localhost:4200"
              - "http://127.0.0.1:4200"
            allowedMethods: [GET, POST, PUT, DELETE, OPTIONS]
            allowedHeaders: [Authorization, Content-Type]
            allowCredentials: false
```

- `[/**]` یعنی «برای همه‌ی مسیرها». `allowedOrigins` فقط همان دو آدرس فرانت‌اند را مجاز می‌کند (نه همه‌ی سایت‌ها — `*` نمی‌گذاریم). `allowedHeaders` هدر `Authorization` را مجاز می‌کند، چون توکن در آن هدر می‌رود.

ب) در `JwtAuthFilter.java` یک `if` اضافه شد:

```java
// درخواست preflight مرورگر (OPTIONS) هدر Authorization ندارد و نباید 401 بگیرد
if ("OPTIONS".equalsIgnoreCase(exchange.getRequest().getMethod().name())) {
    return chain.filter(exchange);
}
```

- چرا؟ چون preflight **هیچ‌وقت** توکن ندارد (مرورگر قبل از اینکه بداند اجازه هست، توکن نمی‌فرستد). اگر فیلتر JWT آن را 401 می‌داد، مرورگر هیچ‌وقت نمی‌توانست به گیت‌وی وصل شود — حتی لاگین هم CORS می‌خورد. پس فیلتر، OPTIONS را بدون چک رد می‌کند و فیلتر CORS خودش جوابش را می‌دهد.

---

## ۴) کد را خط به خط ببینیم

### ۴-۱) `app.config.ts` — تنظیمات سراسری

```typescript
export const appConfig: ApplicationConfig = {
  providers: [
    provideZoneChangeDetection({ eventCoalescing: true }),
    provideHttpClient(withInterceptors([authInterceptor])),
  ],
};
```

- `provideHttpClient` یعنی «سرویس HttpClient را در دسترس همه بگذار» — همان چیزی که `AuthService` و `ApiService` در سازنده‌شان می‌گیرند.
- `withInterceptors([authInterceptor])` یعنی «اینترسپتور احراز هویت را روی همه‌ی درخواست‌ها سوار کن». بدون این خط، هیچ درخواستی توکن نمی‌گرفت.
- `provideZoneChangeDetection` تنظیم استاندارد Angular 20 است (تشخیص تغییر را بهینه می‌کند)؛ ربطی به منطق ما ندارد.

### ۴-۲) `auth.interceptor.ts` — قلب جریان توکن

```typescript
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const token = localStorage.getItem('jwt_token');

  const authReq = token
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(authReq).pipe(
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse && err.status === 401) {
        inject(AuthService).sessionExpired();
      }
      return throwError(() => err);
    }),
  );
};
```

- **توکن را مستقیم از `localStorage` می‌خوانیم** — همان جایی که `AuthService` ذخیره‌اش می‌کند. یک منبع حقیقت (single source of truth).
- **`req.clone(...)` — درخواست‌های HttpClient غیرقابل‌تغییرند.** نمی‌شود روی همان شیء هدر گذاشت؛ باید یک کپی بسازی و هدر را به کپی اضافه کنی. اگر توکن نباشد، درخواست را همان‌طور که هست رد می‌کنیم (لاگین خودش توکن ندارد).
- **`catchError` و 401:** اگر جواب 401 آمد، `AuthService.sessionExpired()` صدا می‌شود — توکن پاک می‌شود و صفحه‌ی لاگین با پیام «نشست تمام شد» نشان داده می‌شود. بعد خطا را دوباره پرتاب می‌کنیم (`throwError`) تا کامپوننتی که درخواست را فرستاده بود هم بفهمد خطا شده (و مثلاً پیام خطای خودش را نشان بدهد).
- **`inject(AuthService)` داخل تابع:** اینترسپتور موقع ساخت `HttpClient` ساخته می‌شود، ولی `AuthService` خودش `HttpClient` می‌خواهد — اگر `AuthService` را در بالای فایل inject می‌کردیم، چرخه‌ی وابستگی پیش می‌آمد. با `inject()` داخل تابع، فقط وقتی 401 آمد سراغ `AuthService` می‌رویم؛ تا آن موقع `HttpClient` کامل ساخته شده است.

### ۴-۳) `auth.service.ts` — لاگین، توکن، خروج

```typescript
const TOKEN_KEY = 'jwt_token';

@Injectable({ providedIn: 'root' })
export class AuthService {
  readonly loggedIn = signal<boolean>(!!localStorage.getItem(TOKEN_KEY));
  readonly username = signal<string | null>(localStorage.getItem(USER_KEY));
  readonly sessionMessage = signal<string>('');

  login(username: string, password: string) {
    return this.http
      .post<LoginResponse>('http://localhost:8080/auth/login', { username, password })
      .pipe(tap((res) => {
        localStorage.setItem(TOKEN_KEY, res.token);
        localStorage.setItem(USER_KEY, username);
        this.username.set(username);
        this.loggedIn.set(true);
      }));
  }

  logout() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    this.username.set(null);
    this.loggedIn.set(false);
  }

  sessionExpired() {
    this.logout();
    this.sessionMessage.set('نشست تمام شد — دوباره لاگین کن');
  }
}
```

- **`signal` یعنی «مقدار زنده».** در Angular جدید، به‌جای متغیر معمولی از `signal` استفاده می‌کنیم: هر وقت `loggedIn` عوض شود، قالب (HTML) خودش تازه می‌شود و بین لاگین و داشبورد جابه‌جا می‌شود — بدون اینکه دستی چیزی را تازه کنی.
- **`providedIn: 'root'`** یعنی این سرویس یکی است و همه‌ی کامپوننت‌ها همان یک نمونه را می‌گیرند (singleton). توکن یک‌جا ذخیره می‌شود، نه در هر کامپوننت جدا.
- **`tap` در `login`:** درخواست لاگین که موفق شد، `tap` توکن را ذخیره می‌کند و `loggedIn` را `true` می‌کند. `tap` یعنی «کنار درخواست یک کار جانبی انجام بده» — خود جواب را عوض نمی‌کند.
- **`loggedIn` در شروع از `localStorage` خوانده می‌شود:** اگر دیروز لاگین کرده باشی و توکن هنوز معتبر باشد، با باز کردن صفحه مستقیم وارد داشبورد می‌شوی — لازم نیست دوباره لاگین کنی.

### ۴-۴) `api.service.ts` — تنها جایی که آدرس API نوشته شده

```typescript
const API_BASE = 'http://localhost:8080';

@Injectable({ providedIn: 'root' })
export class ApiService {
  getMessages() {
    return this.http.get<Message[]>(`${API_BASE}/service-1/messages`);
  }

  createMessage(text: string) {
    return this.http.post<Message>(`${API_BASE}/service-1/messages`, { text });
  }

  getReport() {
    return this.http.get<Report>(`${API_BASE}/service-3/report`);
  }
}
```

- **همه‌ی درخواست‌ها به گیت‌وی می‌روند (`:8080`)، نه مستقیم به سرویس‌ها.** به همین دلیل است که توکن در همه‌ی مسیرها چک می‌شود (درس ۵). اگر روزی گیت‌وی روی آدرس دیگری رفت، فقط همین یک خط عوض می‌شود.
- **`<Message[]>` یعنی «جواب، آرایه‌ای از Message است».** TypeScript با این می‌فهمد `messages` چه فیلدهایی دارد؛ اگر اشتباه تایپی بکنی (`m.wordcount` به‌جای `m.wordCount`)، همان موقع کامپایل خطا می‌گیری — نه وسط اجرا در مرورگر.
- این سرویس **هیچ‌وقت هدر Authorization نمی‌گذارد** — آن کار اینترسپتور است. هر سرویس یک کار می‌کند.

### ۴-۵) `models.ts` — قرارداد داده با بک‌اند

```typescript
export interface Message {
  id: number;
  text: string;
  wordCount: number;
  charCount: number;
  createdAt: string;
  status: 'CREATED' | 'PROCESSED' | 'FAILED';
}
```

- `interface` یعنی «شکل داده» — دقیقاً همان JSON که سرویس ۱ برمی‌گرداند. اگر سرویس فیلدی اضافه کند، اینجا هم باید اضافه شود.
- `status: 'CREATED' | 'PROCESSED' | 'FAILED'` یعنی وضعیت فقط یکی از این سه رشته می‌تواند باشد — اگر جای دیگری `status = 'DONE'` بنویسی، کامپایلر خطا می‌دهد. همان ایده‌ی enum در جاوا (درس ۴)، ولی به سبک TypeScript.

### ۴-۶) `login/login.ts` + `login.html` — فرم ورود

```typescript
export class LoginComponent {
  username = '';
  password = '';
  loading = false;
  error = '';

  onSubmit() {
    this.auth.login(this.username, this.password).subscribe({
      next: () => (this.loading = false),
      error: (err: unknown) => {
        this.loading = false;
        if (err instanceof HttpErrorResponse && err.status === 401) {
          this.error = 'نام کاربری یا رمز اشتباه است';
        } else if (err instanceof HttpErrorResponse && err.status === 0) {
          this.error = 'به گیت‌وی وصل نشد — مطمئن شو سرویس‌ها بالا هستند';
        }
      },
    });
  }
}
```

- **`[(ngModel)]="username"`** یعنی «مقدار این فیلد ورودی و متغیر `username` همیشه با هم برابر باشند» (two-way binding). برای اینکه کار کند، `FormsModule` را در `imports` کامپوننت می‌آوریم.
- **دو نوع خطا را جدا می‌کنیم:** `401` یعنی «نام کاربری یا رمز اشتباه است»؛ `status === 0` یعنی درخواست اصلاً به سرور نرسید (سرور پایین است یا CORS جلویش را گرفت) — پس پیامش فرق می‌کند: «به گیت‌وی وصل نشد».
- **موفق که شد، اینجا کاری نمی‌کنیم** — `AuthService` خودش `loggedIn` را `true` می‌کند و کامپوننت ریشه داشبورد را نشان می‌دهد. کامپوننت لاگین فقط «فرم» است، نه تصمیم‌گیرنده.

### ۴-۷) `messages/messages.ts` — لیست + ساخت پیام + انتظار برای PROCESSED

```typescript
post() {
  this.api.createMessage(text).subscribe({
    next: (created) => {
      this.messages = [...this.messages, created];
      interval(2000).pipe(take(4)).subscribe(() => this.refresh());
    },
  });
}
```

- پیام تازه همان لحظه به لیست اضافه می‌شود (وضعیت `CREATED`)، بعد **۴ بار با فاصله‌ی ۲ ثانیه** لیست تازه می‌شود — تا وقتی سرویس ۲ از راه RabbitMQ پیام را پردازش کرد، برچسبش به `PROCESSED` عوض شود و با چشم دیده شود. این همان «تاخیر ساگا» است که در درس ۴ با `curl` و صبر کردن می‌دیدی؛ اینجا خودکار شده.
- `interval(2000).pipe(take(4))` یعنی «هر ۲ ثانیه یک‌بار، فقط ۴ بار» — بعد از ۴ بار خودش تمام می‌شود و نشتی حافظه نمی‌دهد. اگر بعد از ۸ ثانیه هنوز `CREATED` ماند، دکمه‌ی «تازه‌سازی» هست.
- چرا زنده (WebSocket) نیست؟ چون برای آموزش همین کافی است؛ اتصال زنده (Server-Sent Events یا WebSocket) قدم بعدی است، نه قدم اول.

### ۴-۸) `report/report.ts` — کارت‌های آماری

کامپوننت گزارش فقط `getReport()` را صدا می‌زند و شش عدد را در کارت نشان می‌دهد: همه‌ی پیام‌ها، پردازش‌شده، ناموفق، همه‌ی کلمه‌ها، میانگین کلمه در پیام، و همگام بودن (`inSync`). اگر `inSync` نباشد، یک خط توضیح می‌آید: «همگام نیست — یعنی پیام ناموفقی هست که به سرویس ۲ نرسیده؛ این درست است، نه باگ (درس ۴)». جدول کوچک پایین کارت هم پیام‌های گزارش را با برچسب وضعیت نشان می‌دهد — تا دیده شود سرویس ۳ عددها را از سرویس ۱ و ۲ جمع کرده، نه اینکه خودش ساخته باشد.

### ۴-۹) `app.ts` + `app.html` — پوسته و جابه‌جایی بین دو نما

```html
@if (auth.loggedIn()) {
  <app-messages></app-messages>
  <app-report></app-report>
} @else {
  <app-login></app-login>
}
```

- کامپوننت ریشه فقط **جابه‌جا می‌کند**: اگر لاگین کرده‌ای داشبورد، اگر نه صفحه‌ی لاگین. هیچ منطقی اینجا نیست — هر بخش کار خودش را در کامپوننت خودش انجام می‌دهد.
- **`@if` سینتکس جدید Angular است** (به‌جای `*ngIf` قدیمی). `@for (m of messages; track m.id)` هم همین‌طور — `track m.id` یعنی «هر پیام را با `id`اش دنبال کن تا وقتی لیست تازه می‌شود، Angular همه را از اول نسازد».
- **روتینگ (Router) نداریم.** جابه‌جایی با `@if` است، نه با آدرس صفحه (`/login` و `/messages`). برای یک صفحه با دو نما همین کافی است؛ وقتی صفحه‌ها زیاد شدند، Router قدم بعدی است (آدرس جدا برای هر صفحه، دکمه‌ی برگشت مرورگر، و لینک مستقیم به هر صفحه).

---

## ۵) اجرا — ترتیب مهم است

```
Vault → RabbitMQ → Eureka → Gateway → service-1/2/3 → auth-service → Angular
```

Angular **آخر** بالا می‌آید، چون به گیت‌وی وصل می‌شود — اگر گیت‌وی پایین باشد، صفحه‌ی لاگین خطای «به گیت‌وی وصل نشد» می‌دهد.

**روی کامپیوتر خودت:**

```bash
# بک‌اند را مثل درس ۵ بالا بیاور (Vault، RabbitMQ، Eureka، Gateway، سرویس‌ها، auth-service)

# فرانت‌اند — در پوشه‌ی frontend:
npm install
npm start
```

بعد مرورگر را باز کن: `http://localhost:4200`

- `npm install` فقط بار اول لازم است (وابستگی‌ها را از npm می‌گیرد و در `node_modules` می‌گذارد).
- `npm start` یعنی `ng serve --host 127.0.0.1 --port 4200` — سرور توسعه‌ی Angular روی پورت 4200. با هر تغییر فایل، صفحه خودش تازه می‌شود (بدون ری‌استارت).
- برای خروجی نهایی (فایل‌های استاتیک): `npm run build` — خروجی در `frontend/dist/frontend/browser` می‌آید.

**چرا `--host 127.0.0.1` صریح نوشته شده؟** در تست واقعی روی کامپیوتر وحید (2026-12-19) `ng serve` ساده گفت روی `localhost:4200` بالا آمده، ولی مرورگر و `Invoke-WebRequest` به آن وصل نشدند؛ با `--host 127.0.0.1 --port 4200` همان لحظه باز شد. علت این است که `localhost` می‌تواند اول به IPv6 (`::1`) وصل شود و سرور روی آن آدرسی گوش ندهد که مرورگر سراغش می‌رود. برای همین آدرس و پورت در اسکریپت `start` در `package.json` صریح شده‌اند تا `npm start` روی هر ماشینی همان رفتار را داشته باشد. مرورگر را با `http://localhost:4200` باز کن، چون `redirect_uri` لاگین SSO در درس ۷ روی همین آدرس ثبت شده است.

---

## ۶) تست واقعی — هر مسیر، با دستور و خروجی دقیق

همه‌ی تست‌ها با Vault و RabbitMQ و هر ۶ سرویس بالا و `ng serve` روی `:4200` انجام شد. چون مرورگر در این ماشین ابزار مستقیم ندارد، همان درخواست‌هایی را که رابط کاربری می‌فرستد با `curl` زدیم (با همان هدر `Origin: http://localhost:4200` که مرورگر می‌فرستد) و صفحه‌ی سرو‌شده را هم چک کردیم.

### مسیر (۰) — CORS preflight: مرورگر اجازه می‌گیرد

```bash
curl -X OPTIONS http://localhost:8080/auth/login \
  -H "Origin: http://localhost:4200" \
  -H "Access-Control-Request-Method: POST" \
  -H "Access-Control-Request-Headers: authorization,content-type"
```

```
HTTP/1.1 200 OK
Access-Control-Allow-Origin: http://localhost:4200
Access-Control-Allow-Methods: GET,POST,PUT,DELETE,OPTIONS
Access-Control-Allow-Headers: authorization, content-type
```

- بدون این جواب، مرورگر هیچ درخواستی به گیت‌وی نمی‌فرستاد. این همان تستی است که `curl` معمولی هرگز نمی‌کند — چون `curl` مرورگر نیست.

### مسیر (الف) — لاگین: توکن را بگیر (همان کاری که فرم لاگین می‌کند)

```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"vahid","password":"1234"}'
```

توکن ۱۳۱ کاراکتری برگشت (مثل درس ۵).

### مسیر (ب) — پیام‌ها با توکن: 200

```bash
curl http://localhost:8080/service-1/messages -H "Authorization: Bearer <TOKEN>"
```

```
[]
HTTP 200
```

- خالی است چون سرویس‌ها تازه بالا آمده‌اند (داده در حافظه است) — ولی **200** گرفتیم، یعنی فیلتر توکن را قبول کرد.

### مسیر (ج) — پیام‌ها بدون توکن: 401 — و این بار با هدر CORS

```bash
curl -i http://localhost:8080/service-1/messages -H "Origin: http://localhost:4200"
```

```
HTTP/1.1 401 Unauthorized
Access-Control-Allow-Origin: http://localhost:4200
{"error":"Unauthorized","message":"توکن نیست — اول لاگین کن"}
```

- نکته‌ی مهم: جواب 401 **هدر CORS را هم دارد**. اگر نداشت، مرورگر بدنه‌ی 401 را نمی‌خواند و رابط کاربری به‌جای «نشست تمام شد» فقط یک خطای شبکه می‌دید. این به‌خاطر این است که فیلتر CORS قبل از فیلتر JWT اجرا می‌شود.

### مسیر (د) — ساخت پیام: CREATED و بعد PROCESSED

```bash
curl -X POST http://localhost:8080/service-1/messages \
  -H "Authorization: Bearer <TOKEN>" -H "Content-Type: application/json" \
  -d '{"text":"hello angular world"}'
```

```json
{"id":1,"text":"hello angular world","wordCount":3,"charCount":19,"status":"CREATED"}
HTTP 200
```

بعد از ۴ ثانیه، همان پیام:

```json
{"id":1,"text":"hello angular world","wordCount":3,"charCount":19,"status":"PROCESSED"}
```

- ساگا از مسیر رابط کاربری هم سالم است: پیام ساخته شد، سرویس ۲ از RabbitMQ گرفت، پردازش کرد، وضعیت عوض شد. در صفحه، برچسب پیام بعد از چند ثانیه از «ساخته شده» به «پردازش شده» عوض می‌شود — همان چیزی که polling در `messages.ts` نشان می‌دهد.

### مسیر (هـ) — پیام ناموفق: FAILED و inSync=false

```bash
curl -X POST http://localhost:8080/service-1/messages \
  -H "Authorization: Bearer <TOKEN>" -H "Content-Type: application/json" \
  -d '{"text":"this will fail please"}'
```

```json
{"totalMessages":2,"totalWords":7,"averageWords":3.5,
 "processedMessages":1,"failedMessages":1,"inSync":false,
 "messages":[
   {"id":1,"text":"hello angular world","status":"PROCESSED"},
   {"id":2,"text":"this will fail please","status":"FAILED"}
 ]}
HTTP 200
```

- پیام دوم `FAILED` شد و در گزارش `failedMessages=1` و `inSync=false` دیده می‌شود — دقیقاً همان چیزی که کارت‌های گزارش در صفحه نشان می‌دهند.

### مسیر (و) — رمز اشتباه: همان پیامی که فرم لاگین نشان می‌دهد

```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" -d '{"username":"vahid","password":"wrong"}'
```

```json
{"error":"نام کاربری یا رمز اشتباه است"}
HTTP 401
```

### مسیر (ز) — صفحه‌ی سرو‌شده: Angular واقعاً بالا آمده

```bash
curl http://127.0.0.1:4200/
```

- `index.html` با `dir="rtl"` و `lang="fa"` برگشت؛ فایل‌های `main.js` و `polyfills.js` با 200 سرو شدند؛ داخل `main.js` همان فراخوانی‌هایی هست که رابط کاربری می‌کند (`auth/login`، `localhost:8080`، `service-1/messages`، `service-3/report`).
- و `ng build` هم پاس شد: خروجی ۲۴۷ کیلوبایت (۷۰ کیلوبایت بعد از فشرده‌سازی) و فایل `dist/frontend/browser/index.html` برچسب `<app-root>` را دارد.

---

## ۷) نکته‌هایی که باید صادقانه بدانی

1. **CORS را در گیت‌وی گذاشتیم، نه پراکسی dev.** دلیلش در بخش ۳ هست: پراکسی فقط موقع `ng serve` کار می‌کند، ولی تنظیم گیت‌وی با خروجی `ng build` هم کار می‌کند. بهایش این است که گیت‌وی یک فایل عوض شد (`application.yml` + یک `if` در `JwtAuthFilter`) و جار آن دوباره ساخته شد — روی کامپیوتر تو با `mvn package` معمولی ساخته می‌شود؛ اینجا به‌خاطر 403 سندباکس، وابستگی‌ها را با `curl` تکمیل کردیم (مثل درس‌های قبل).
2. **به‌روزرسانی زنده نیست — polling است.** بعد از ساخت پیام، ۴ بار با فاصله‌ی ۲ ثانیه لیست تازه می‌شود. اگر پردازش بیشتر از ۸ ثانیه طول بکشد، باید دکمه‌ی «تازه‌سازی» را بزنی. اتصال زنده (WebSocket یا Server-Sent Events) قدم بعدی است.
3. **روتینگ نداریم.** جابه‌جایی بین لاگین و داشبورد با `@if` است، نه با آدرس صفحه. یعنی نمی‌شود لینک مستقیم به «صفحه‌ی گزارش» فرستاد و دکمه‌ی برگشت مرورگر هم لاگین/داشبورد را عوض نمی‌کند. Router قدم بعدی است.
4. **تست واحد (unit test) نداریم.** `ng test` و Karma را اصلاً نصب نکردیم — فقط `ng build` و `ng serve`. تست فرانت‌اند (Jasmine/Karma) را می‌شود بعداً اضافه کرد.
5. **فقط گیت‌وی توکن را چک می‌کند** (همان نکته‌ی درس ۵). رابط کاربری فقط با گیت‌وی حرف می‌زند، پس این مشکل در عمل دیده نمی‌شود — ولی اگر کسی مستقیم به `:8081` بزند، بدون توکن هم جواب می‌گیرد.
6. **داده‌ها هنوز در حافظه‌اند.** با ری‌استارت سرویس‌ها، پیام‌ها پاک می‌شوند و صفحه خالی می‌شود. دیتابیس قدم بعدی است (بعد از Kubernetes، یا هم‌زمان با آن).
7. **توکن در `localStorage` است — و این یعنی هر اسکریپتی در همان صفحه می‌تواند آن را بخواند.** برای آموزش قابل قبول است؛ در سیستم واقعی، اگر XSS پیش بیاید توکن لو می‌رود. راه امن‌تر، کوکی `HttpOnly` است (که جاوااسکریپت نمی‌تواند بخواند) — ولی آن راه خودش پیچیدگی CORS و CSRF دارد و برای قدم اول زیادی است.
8. **فونت وزیرمتن از Google Fonts می‌آید.** اگر اینترنت نباشد یا Google Fonts در دسترس نباشد، فونت سیستم جای آن می‌نشیند و صفحه کمی فرق می‌کند، ولی کار می‌کند.

---

## ۸) فایل‌های این درس — چه اضافه شد، چه عوض شد

**جدید — `frontend/` (اپ Angular 20، standalone):**
- `package.json` — Angular 20.3.0 + CLI 20.3.42 + TypeScript 5.9.2 (بدون Router و بدون Karma — عمداً مینیمال).
- `angular.json`، `tsconfig.json`، `tsconfig.app.json` — تنظیمات استاندارد Angular 20.
- `src/index.html` — `lang="fa"` و `dir="rtl"` + فونت وزیرمتن.
- `src/styles.css` — استایل سراسری تمیز (کارت، دکمه، ورودی، برچسب وضعیت).
- `src/main.ts` + `src/app/app.config.ts` — نقطه‌ی ورود + `provideHttpClient` با اینترسپتور.
- `src/app/models.ts` — `Message`، `Report`، `LoginResponse` (قرارداد با بک‌اند).
- `src/app/auth.service.ts` — لاگین، ذخیره‌ی توکن در `localStorage`، خروج، `sessionExpired`.
- `src/app/api.service.ts` — `getMessages`، `createMessage`، `getReport` — همه به گیت‌وی (`:8080`).
- `src/app/auth.interceptor.ts` — اضافه کردن `Authorization: Bearer` به همه‌ی درخواست‌ها + 401 یعنی برگرد به لاگین.
- `src/app/login/` — فرم ورود + پیام خطای فارسی + راهنمای کاربر دمو.
- `src/app/messages/` — لیست پیام‌ها + فرم ساخت + polling چهارباره بعد از ساخت + دکمه‌ی تازه‌سازی.
- `src/app/report/` — شش کارت آماری + برچسب همگام بودن + جدول پیام‌های گزارش.
- `src/app/app.ts` + `app.html` + `app.css` — پوسته: سربرگ + جابه‌جایی لاگین/داشبورد.
- `public/favicon.svg` — آیکون صفحه (SVG متنی؛ فایل باینری ico با روش پوش ما نمی‌رود، پس آیکون را SVG کردیم تا چیزی جا نماند).

**تغییر — گیت‌وی (برای CORS):**
- `api-gateway/src/main/resources/application.yml` — `globalcors` با `allowedOrigins` برای `localhost:4200` و `127.0.0.1:4200`.
- `api-gateway/src/main/java/com/vahid/microservices/gateway/security/JwtAuthFilter.java` — رد کردن `OPTIONS` (preflight) بدون چک توکن.
- جار گیت‌وی دوباره ساخته شد (با همان روال آفلاین + تکمیل با curl که در درس‌های قبل بود).

**تغییر — `README.md`:** بخش «رابط Angular» + جدول ماژول‌ها + نقشه‌ی معماری (دیگر «بعداً» نیست).

**منطق سرویس‌های ۱ تا ۳ و auth-service:** دست نخورده — فقط گیت‌وی حالا CORS را هم جواب می‌دهد.

---

## ۹) قدم بعد

حالا سیستم یک «صورت» دارد: لاگین می‌کنی، پیام می‌سازی، پردازش شدنش را با چشم می‌بینی و گزارش را می‌خوانی — همه از راه گیت‌وی و با توکن. قدم بعدی طبق نقشه، **Kubernetes** است — استقرار نهایی: همه‌ی سرویس‌ها (به‌علاوه‌ی RabbitMQ و Vault) با هم بالا بیایند، بدون اینکه دستی هر کدام را در یک ترمینال جدا اجرا کنی.

---

*ساخته و تست شده به‌صورت محلی در ۲۰۲۶-۱۲-۰۱ — پوش شده در ۲۰۲۶-۱۲-۱۵ (کامیت `5c97a99`).*
