import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService, UAA_BASE } from './auth.service';

// اینترسپتور احراز هویت — روی «همه‌ی» درخواست‌های HTTP اجرا می‌شود (app.config).
// کارش دو تاست:
//  ۱) اگر access_token هست، آن را به‌صورت هدر Authorization: Bearer <token>
//     به درخواست‌های API (گیت‌وی) اضافه می‌کند.
//  ۲) اگر جواب 401 آمد (توکن نیست یا منقضی شده)، نشست محلی را تمام می‌کند.
// درخواست‌های خود UAA (مثل تبدیل کد به توکن) از این قاعده بیرون‌اند:
// آن‌ها توکن Bearer نمی‌خواهند و 401شان یعنی خطای جریان لاگین، نه تمام‌شدن نشست.
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (req.url.startsWith(UAA_BASE)) {
    return next(req);
  }

  const token = sessionStorage.getItem('access_token');

  // درخواست را «کپی» می‌کنیم و هدر را به کپی اضافه می‌کنیم
  // (درخواست‌های HttpClient غیرقابل‌تغییرند — نمی‌شود همان شیء را دست‌کاری کرد).
  const authReq = token
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;

  return next(authReq).pipe(
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse && err.status === 401) {
        // inject را اینجا (داخل تابع) صدا می‌زنیم تا چرخه‌ی وابستگی پیش نیاید
        inject(AuthService).sessionExpired();
      }
      return throwError(() => err);
    }),
  );
};
