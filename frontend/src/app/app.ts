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
  // وضعیت برگشت از UAA در AuthService است (auth.isCallback) تا کامپوننت
  // callback بعد از گرفتن توکن بتواند آن را false کند.
  constructor(public auth: AuthService) {}
}
