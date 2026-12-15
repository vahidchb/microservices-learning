import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AuthService } from './auth.service';
import { LoginComponent } from './login/login';
import { MessagesComponent } from './messages/messages';
import { ReportComponent } from './report/report';

// کامپوننت ریشه — پوسته‌ی برنامه.
// کارش فقط جابه‌جایی بین دو نماست: اگر لاگین نکرده‌ای، صفحه‌ی لاگین؛
// اگر لاگین کرده‌ای، داشبورد (پیام‌ها + گزارش). هیچ منطق دیگری اینجا نیست —
// هر بخش کار خودش را در کامپوننت خودش انجام می‌دهد.
@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, LoginComponent, MessagesComponent, ReportComponent],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  constructor(public auth: AuthService) {}
}
