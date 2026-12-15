import { Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { tap } from 'rxjs/operators';
import { LoginResponse } from './models';

// کلید توکن در localStorage — مرورگر آن را حتی بعد از بستن تب نگه می‌دارد،
// پس با رفرش صفحه لازم نیست دوباره لاگین کنی (تا وقتی توکن منقضی نشده).
const TOKEN_KEY = 'jwt_token';
const USER_KEY = 'jwt_username';

@Injectable({ providedIn: 'root' })
export class AuthService {
  // signal یعنی «مقدار زنده»: هر وقت عوض شود، قالب (HTML) خودش تازه می‌شود.
  // loggedIn را کامپوننت ریشه می‌خواند تا بین صفحه‌ی لاگین و داشبورد جابه‌جا شود.
  readonly loggedIn = signal<boolean>(!!localStorage.getItem(TOKEN_KEY));
  readonly username = signal<string | null>(localStorage.getItem(USER_KEY));
  // پیامی که وقتی نشست تمام می‌شود (401) روی صفحه‌ی لاگین نشان داده می‌شود.
  readonly sessionMessage = signal<string>('');

  constructor(private http: HttpClient) {}

  // لاگین: نام کاربری و رمز را به گیت‌وی می‌فرستد، توکن را می‌گیرد و ذخیره می‌کند.
  // مسیر /auth/login عمومی است — فیلتر JWT گیت‌وی آن را بدون توکن رد می‌کند (درس ۵).
  login(username: string, password: string) {
    return this.http
      .post<LoginResponse>('http://localhost:8080/auth/login', { username, password })
      .pipe(
        tap((res) => {
          localStorage.setItem(TOKEN_KEY, res.token);
          localStorage.setItem(USER_KEY, username);
          this.username.set(username);
          this.sessionMessage.set('');
          this.loggedIn.set(true);
        }),
      );
  }

  // خروج: توکن را پاک می‌کند و برمی‌گردیم به صفحه‌ی لاگین.
  logout() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    this.username.set(null);
    this.loggedIn.set(false);
  }

  // وقتی اینترسپتور 401 می‌گیرد (توکن منقضی شده)، صدا می‌زند:
  // توکن پاک می‌شود و روی صفحه‌ی لاگین دلیلش نوشته می‌شود.
  sessionExpired() {
    this.logout();
    this.sessionMessage.set('نشست تمام شد — دوباره لاگین کن');
  }
}
