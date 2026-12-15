import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AuthService } from './auth.service';
import { LoginComponent } from './login/login';
import { CallbackComponent } from './callback/callback';
import { MessagesComponent } from './messages/messages';
import { ReportComponent } from './report/report';

// کامپوننت ریشه — پوسته‌ی برنامه.
// سه نما دارد: برگشت از UAA (/callback)، صفحه‌ی ورود SSO، و داشبورد.
// Router نداریم (عمداً ساده نگهش داشتیم)؛ مسیر را از نوار آدرس می‌خوانیم.
@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, LoginComponent, CallbackComponent, MessagesComponent, ReportComponent],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  // آیا الان روی آدرس برگشت از UAA هستیم؟ (http://localhost:4200/callback)
  readonly isCallback = window.location.pathname === '/callback';

  constructor(public auth: AuthService) {}
}
