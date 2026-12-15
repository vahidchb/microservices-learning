import { bootstrapApplication } from '@angular/platform-browser';
import { appConfig } from './app/app.config';
import { App } from './app/app';

// نقطه‌ی ورود برنامه: کامپوننت ریشه (App) را با تنظیمات appConfig بالا می‌آورد.
bootstrapApplication(App, appConfig)
  .catch((err) => console.error(err));
