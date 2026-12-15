import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Message, Report } from './models';

// تنها جایی که آدرس API نوشته شده — همه‌ی درخواست‌ها به گیت‌وی می‌روند،
// نه مستقیم به سرویس‌ها. به همین دلیل است که توکن (درس ۵) در همه‌ی مسیرها چک می‌شود.
// اگر روزی گیت‌وی روی آدرس دیگری رفت، فقط همین یک خط عوض می‌شود.
const API_BASE = 'http://localhost:8080';

@Injectable({ providedIn: 'root' })
export class ApiService {
  constructor(private http: HttpClient) {}

  // لیست پیام‌ها — سرویس ۱ (از راه گیت‌وی: /service-1/messages)
  getMessages() {
    return this.http.get<Message[]>(`${API_BASE}/service-1/messages`);
  }

  // ساخت پیام جدید — سرویس ۱ ذخیره می‌کند و رویداد را به RabbitMQ می‌فرستد (درس ۲ و ۴)
  createMessage(text: string) {
    return this.http.post<Message>(`${API_BASE}/service-1/messages`, { text });
  }

  // گزارش تجمیعی — سرویس ۳ (از راه گیت‌وی: /service-3/report)
  getReport() {
    return this.http.get<Report>(`${API_BASE}/service-3/report`);
  }
}
