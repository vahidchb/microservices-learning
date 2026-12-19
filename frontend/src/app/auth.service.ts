import { Injectable, signal } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { TokenResponse } from './models';

// احراز هویت استاندارد SSO (درس ۷) — Angular دیگر فرم لاگین ندارد.
// جریان Authorization Code + PKCE:
//  ۱) login(): مرورگر می‌رود صفحه‌ی لاگین UAA (:8084) — رمز فقط آنجا وارد می‌شود،
//     Angular هرگز رمز کاربر را نمی‌بیند (همین یعنی SSO استاندارد).
//  ۲) UAA بعد از لاگین، مرورگر را با یک «کد» یک‌بارمصرف برمی‌گرداند به /callback.
//  ۳) handleCallback(): کد + code_verifier را به UAA می‌دهیم و توکن‌ها را می‌گیریم.
//  ۴) logout(): خروج مرکزی از UAA (end_session) — نشست UAA هم بسته می‌شود.
// آدرس UAA ثابت و مستقیم است، از گیت‌وی نمی‌گذرد: مرورگر باید صفحه‌ی لاگینش را ببیند.
export const UAA_BASE = 'http://localhost:8084';
const CLIENT_ID = 'angular-app';
const REDIRECT_URI = 'http://localhost:4200/callback';

// توکن‌ها در sessionStorage‌اند (نه localStorage درس ۶): با بستن تب پاک می‌شوند.
// هنوز در برابر XSS آسیب‌پذیرند — در سیستم واقعی یا توکن کوتاه‌عمر + refresh
// چرخشی می‌گذارند یا الگوی BFF (توکن سمت سرور) — در درس ۷ گفته‌ایم.
const ACCESS_TOKEN_KEY = 'access_token';
const ID_TOKEN_KEY = 'id_token';
const USER_KEY = 'username';
const VERIFIER_KEY = 'pkce_code_verifier';
const STATE_KEY = 'oauth_state';

@Injectable({ providedIn: 'root' })
export class AuthService {
  // signal یعنی «مقدار زنده»: هر وقت عوض شود، قالب (HTML) خودش تازه می‌شود.
  // آیا الان روی آدرس برگشت از UAA هستیم؟ (http://localhost:4200/callback)
  // signal است، نه مقدار ثابت: بعد از گرفتن توکن، کامپوننت callback آن را
  // false می‌کند تا داشبورد بدون رفرش دستی نشان داده شود.
  readonly isCallback = signal<boolean>(window.location.pathname === '/callback');
  readonly loggedIn = signal<boolean>(!!sessionStorage.getItem(ACCESS_TOKEN_KEY));
  readonly username = signal<string | null>(sessionStorage.getItem(USER_KEY));
  // پیامی که وقتی نشست تمام می‌شود (401) روی صفحه‌ی ورود نشان داده می‌شود.
  readonly sessionMessage = signal<string>('');

  constructor(private http: HttpClient) {}

  // قدم ۱ لاگین: ساخت PKCE و فرستادن مرورگر به صفحه‌ی لاگین UAA.
  // PKCE یعنی: یک راز تصادفی (code_verifier) می‌سازیم و فقط هش آن (code_challenge)
  // را به UAA می‌فرستیم؛ موقع گرفتن توکن، خود راز را نشان می‌دهیم تا UAA مطمئن شود
  // همان برنامه‌ای هستیم که جریان را شروع کرده — اگر کسی کد را وسط راه بدزدد،
  // بدون راز به دردش نمی‌خورد. کلاینت عمومی (بدون client_secret) به همین نیاز دارد.
  async login(): Promise<void> {
    const verifier = randomBase64Url(32);
    const challenge = await sha256Base64Url(verifier);
    // state یک مقدار تصادفی دیگر است: وقتی UAA برمی‌گردد، چکش می‌کنیم تا مطمئن شویم
    // این برگشت جواب همان درخواستی است که خودمان فرستادیم (ضد CSRF).
    const state = randomBase64Url(16);

    sessionStorage.setItem(VERIFIER_KEY, verifier);
    sessionStorage.setItem(STATE_KEY, state);

    const params = new URLSearchParams({
      response_type: 'code',
      client_id: CLIENT_ID,
      redirect_uri: REDIRECT_URI,
      scope: 'openid profile',
      state,
      code_challenge: challenge,
      code_challenge_method: 'S256',
    });
    // رفتن به صفحه‌ی لاگین UAA — از اینجا به بعد رمز دست UAA است، نه ما
    window.location.href = `${UAA_BASE}/oauth2/authorize?${params.toString()}`;
  }

  // قدم ۳: برگشت از UAA با کد — کد را با توکن عوض کن.
  // کامپوننت callback این را صدا می‌زند.
  async handleCallback(code: string, state: string | null): Promise<void> {
    const expectedState = sessionStorage.getItem(STATE_KEY);
    const verifier = sessionStorage.getItem(VERIFIER_KEY);
    if (!verifier || !state || state !== expectedState) {
      throw new Error('state نامعتبر است — جریان لاگین را از اول شروع کن');
    }

    // درخواست توکن فرم‌انکدشده است (استاندارد OAuth2)، نه JSON.
    // این تماس مستقیم به UAA می‌رود و CORS آن را UAA اجازه داده (درس ۷).
    const body = new HttpParams()
      .set('grant_type', 'authorization_code')
      .set('code', code)
      .set('redirect_uri', REDIRECT_URI)
      .set('client_id', CLIENT_ID)
      .set('code_verifier', verifier);

    const tokens = await firstValueFrom(
      this.http.post<TokenResponse>(`${UAA_BASE}/oauth2/token`, body.toString(), {
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      }),
    );

    sessionStorage.setItem(ACCESS_TOKEN_KEY, tokens.access_token);
    if (tokens.id_token) {
      sessionStorage.setItem(ID_TOKEN_KEY, tokens.id_token);
      // اسم کاربر از id_token می‌آید (ادعای name/preferred_username) —
      // همان کارتی که UAA برای معرفی کاربر به Angular داده (OpenID Connect)
      const claims = decodeJwtPayload(tokens.id_token);
      const name = claims['name'] ?? claims['preferred_username'] ?? claims['sub'];
      if (typeof name === 'string') {
        sessionStorage.setItem(USER_KEY, name);
        this.username.set(name);
      }
    }
    // راز PKCE و state یک‌بارمصرف بودند؛ پاکشان کن
    sessionStorage.removeItem(VERIFIER_KEY);
    sessionStorage.removeItem(STATE_KEY);
    this.sessionMessage.set('');
    this.loggedIn.set(true);
  }

  // خروج مرکزی: فقط توکن‌های خودمان را پاک نمی‌کنیم؛ به UAA هم می‌گوییم
  // نشست لاگین را ببندد (end_session) تا دفعه‌ی بعد دوباره رمز بخواهد.
  // id_token_hint به UAA می‌گوید کدام نشست را ببندد.
  logout(): void {
    const idToken = sessionStorage.getItem(ID_TOKEN_KEY);
    this.clearTokens();
    const params = new URLSearchParams({
      post_logout_redirect_uri: 'http://localhost:4200/',
    });
    if (idToken) {
      params.set('id_token_hint', idToken);
    }
    window.location.href = `${UAA_BASE}/connect/logout?${params.toString()}`;
  }

  // وقتی اینترسپتور 401 می‌گیرد (توکن منقضی شده)، صدا می‌زند:
  // توکن‌های محلی پاک می‌شوند و روی صفحه‌ی ورود دلیلش نوشته می‌شود.
  // نشست UAA را نمی‌بندیم — اگر هنوز زنده باشد، لاگین بعدی بدون رمز انجام می‌شود (SSO).
  sessionExpired(): void {
    this.clearTokens();
    this.sessionMessage.set('نشست تمام شد — دوباره لاگین کن');
  }

  private clearTokens(): void {
    sessionStorage.removeItem(ACCESS_TOKEN_KEY);
    sessionStorage.removeItem(ID_TOKEN_KEY);
    sessionStorage.removeItem(USER_KEY);
    this.username.set(null);
    this.loggedIn.set(false);
  }
}

// رشته‌ی تصادفی امن به‌صورت base64url (بدون + و / و = که در URL دردسر درست می‌کنند)
function randomBase64Url(byteCount: number): string {
  const bytes = new Uint8Array(byteCount);
  crypto.getRandomValues(bytes);
  return base64UrlEncode(bytes);
}

// هش SHA-256 به‌صورت base64url — همان code_challenge در PKCE (روش S256)
async function sha256Base64Url(text: string): Promise<string> {
  const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(text));
  return base64UrlEncode(new Uint8Array(digest));
}

function base64UrlEncode(bytes: Uint8Array): string {
  let binary = '';
  bytes.forEach((b) => (binary += String.fromCharCode(b)));
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

// خواندن بخش payload یک JWT بدون چک‌کردن امضا — فقط برای نشان‌دادن اسم کاربر.
// اعتماد امنیتی به این خواندن نیست: امضا را گیت‌وی و سرویس‌ها چک می‌کنند.
function decodeJwtPayload(jwt: string): Record<string, unknown> {
  const payload = jwt.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
  const json = decodeURIComponent(
    atob(payload)
      .split('')
      .map((c) => '%' + c.charCodeAt(0).toString(16).padStart(2, '0'))
      .join(''),
  );
  return JSON.parse(json) as Record<string, unknown>;
}
