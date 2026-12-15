import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AuthService } from '../auth.service';

// صفحه‌ی ورود — دیگر فرم نام کاربری/رمز ندارد (درس ۷).
// لاگین فقط در UAA انجام می‌شود (SSO)؛ این صفحه فقط یک دکمه است که
// مرورگر را به صفحه‌ی لاگین مرکزی می‌فرستد. رمز کاربر هرگز به Angular نمی‌رسد.
@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './login.html',
  styleUrl: './login.css',
})
export class LoginComponent {
  constructor(public auth: AuthService) {}

  onLogin() {
    // ساخت PKCE و redirect به UAA — بقیه‌ی جریان در AuthService و callback است
    void this.auth.login();
  }
}
