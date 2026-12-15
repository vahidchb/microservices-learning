import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '../auth.service';

// صفحه‌ی لاگین — اولین چیزی که کاربر می‌بیند.
// فرم ساده است: نام کاربری + رمز، با ngModel به فیلدهای کلاس وصل شده‌اند.
// (FormsModule را باید در imports آورد، وگرنه [(ngModel)] کار نمی‌کند.)
@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './login.html',
  styleUrl: './login.css',
})
export class LoginComponent {
  username = '';
  password = '';
  loading = false;
  error = '';

  constructor(public auth: AuthService) {}

  onSubmit() {
    this.error = '';
    this.loading = true;
    this.auth.login(this.username, this.password).subscribe({
      // موفق: AuthService توکن را ذخیره می‌کند و loggedIn را true می‌کند؛
      // کامپوننت ریشه خودش داشبورد را نشان می‌دهد — اینجا کاری لازم نیست.
      next: () => (this.loading = false),
      error: (err: unknown) => {
        this.loading = false;
        if (err instanceof HttpErrorResponse && err.status === 401) {
          this.error = 'نام کاربری یا رمز اشتباه است';
        } else if (err instanceof HttpErrorResponse && err.status === 0) {
          this.error = 'به گیت‌وی وصل نشد — مطمئن شو سرویس‌ها بالا هستند';
        } else {
          this.error = 'خطای ناشناخته — دوباره تلاش کن';
        }
      },
    });
  }
}
