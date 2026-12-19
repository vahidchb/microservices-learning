import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AuthService } from '../auth.service';

// صفحه‌ی برگشت از UAA — آدرسش http://localhost:4200/callback است،
// همان redirect_uri که در UAA برای کلاینت angular-app ثبت شده.
// UAA بعد از لاگین، مرورگر را با ?code=...&state=... به اینجا می‌فرستد؛
// ما کد را با توکن عوض می‌کنیم و برمی‌گردیم به داشبورد.
// کاربر این صفحه را فقط یک لحظه می‌بیند («در حال ورود…»).
@Component({
  selector: 'app-callback',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './callback.html',
  styleUrl: './callback.css',
})
export class CallbackComponent implements OnInit {
  error = '';

  constructor(private auth: AuthService) {}

  async ngOnInit(): Promise<void> {
    const params = new URLSearchParams(window.location.search);
    const code = params.get('code');
    const state = params.get('state');
    const oauthError = params.get('error');

    if (oauthError || !code) {
      this.error = 'لاگین کامل نشد — دوباره تلاش کن';
      return;
    }

    try {
      // تبدیل کد به توکن (با PKCE) — جزئیات در AuthService
      await this.auth.handleCallback(code, state);
      // کد یک‌بارمصرف از نوار آدرس پاک شود و داشبورد نشان داده شود.
      // replaceState فقط آدرس را عوض می‌کند و صفحه را دوباره نمی‌سازد؛
      // برای همین isCallback را هم false می‌کنیم تا قالب از صفحه‌ی
      // «در حال ورود…» به داشبورد برود و رفرش دستی لازم نباشد.
      window.history.replaceState({}, '', '/');
      this.auth.isCallback.set(false);
    } catch {
      this.error = 'گرفتن توکن از UAA نشد — مطمئن شو UAA بالا است و دوباره تلاش کن';
    }
  }

  backHome() {
    window.location.href = '/';
  }
}
