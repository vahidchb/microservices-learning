import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

// اینترسپتور احراز هویت — روی «همه‌ی» درخواست‌های HTTP اجرا می‌شود (app.config).
// کارش دو تاست:
//  ۱) اگر توکن در localStorage هست، آن را به‌صورت هدر Authorization: Bearer <token>
//     به درخواست اضافه می‌کند — تا لازم نباشد هر سرویس جدا جدا هدر بگذارد.
//  ۲) اگر جواب 401 آمد (توکن نیست یا منقضی شده)، نشست را تمام می‌کند تا
//     کاربر به صفحه‌ی لاگین برگردد.
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  // توکن را مستقیم از localStorage می‌خوانیم — همان جایی که AuthService ذخیره‌اش می‌کند.
  const token = localStorage.getItem('jwt_token');

  // درخواست را «کپی» می‌کنیم و هدر را به کپی اضافه می‌کنیم
  // (درخواست‌های HttpClient غیرقابل‌تغییرند — نمی‌شود همان شیء را دست‌کاری کرد).
  const authReq = token
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(authReq).pipe(
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse && err.status === 401) {
        // 401 یعنی توکن رد شد — نشست تمام است.
        // inject را اینجا (داخل تابع) صدا می‌زنیم تا چرخه‌ی وابستگی پیش نیاید:
        // اینترسپتور موقع ساخت HttpClient ساخته می‌شود، ولی AuthService خودش HttpClient می‌خواهد.
        inject(AuthService).sessionExpired();
      }
      return throwError(() => err);
    }),
  );
};
