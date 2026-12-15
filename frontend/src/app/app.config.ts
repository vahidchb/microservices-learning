import { ApplicationConfig, provideZoneChangeDetection } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { authInterceptor } from './auth.interceptor';

// تنظیمات سراسری برنامه — اینجا به Angular می‌گوییم:
// ۱) HttpClient را بده (برای همه‌ی درخواست‌های HTTP)
// ۲) اینترسپتور احراز هویت را روی همه‌ی درخواست‌ها سوار کن (توکن Bearer را اضافه می‌کند)
export const appConfig: ApplicationConfig = {
  providers: [
    provideZoneChangeDetection({ eventCoalescing: true }),
    provideHttpClient(withInterceptors([authInterceptor])),
  ],
};
