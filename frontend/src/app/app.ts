import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AuthService } from './auth.service';
import { CallbackComponent } from './callback/callback';
import { MessagesComponent } from './messages/messages';
import { ReportComponent } from './report/report';

// کامپوننت ریشه — پوسته‌ی برنامه.
// دو نما دارد: برگشت از UAA (/callback) و داشبورد.
// صفحه‌ی ورود جدا نداریم: اگر توکن نباشد، مستقیم به لاگین UAA می‌رویم.
// Router نداریم (عمداً ساده نگهش داشتیم)؛ مسیر را از نوار آدرس می‌خوانیم.
@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, CallbackComponent, MessagesComponent, ReportComponent],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  // وضعیت برگشت از UAA در AuthService است (auth.isCallback) تا کامپوننت
  // callback بعد از گرفتن توکن بتواند آن را false کند.
  constructor(public auth: AuthService) {
    // بدون توکن و خارج از callback یعنی باید لاگین شود؛
    // صفحه‌ی واسط نشان نمی‌دهیم، مستقیم به صفحه‌ی لاگین UAA می‌رویم.
    if (!auth.isCallback() && !auth.loggedIn()) {
      void auth.login();
    }
  }
}
