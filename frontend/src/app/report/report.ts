import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ApiService } from '../api.service';
import { Message, Report } from '../models';

// گزارش تجمیعی سرویس ۳ — عددها را از /service-3/report می‌گیرد.
// inSync یعنی «تعداد پیام‌های سرویس ۱ با سرویس ۲ برابر است؟»
// بعد از یک پیام ناموفق (fail) این مقدار false می‌شود — و این درست است، نه باگ (درس ۴).
@Component({
  selector: 'app-report',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './report.html',
  styleUrl: './report.css',
})
export class ReportComponent implements OnInit {
  report: Report | null = null;
  loading = false;
  error = '';

  constructor(private api: ApiService) {}

  ngOnInit() {
    this.refresh();
  }

  refresh() {
    this.loading = true;
    this.error = '';
    this.api.getReport().subscribe({
      next: (r) => {
        this.report = r;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
        this.error = 'گزارش خوانده نشد';
      },
    });
  }

  statusClass(status: Message['status']): string {
    if (status === 'PROCESSED') return 'badge badge-processed';
    if (status === 'FAILED') return 'badge badge-failed';
    return 'badge badge-created';
  }

  statusFa(status: Message['status']): string {
    if (status === 'PROCESSED') return 'پردازش شده';
    if (status === 'FAILED') return 'ناموفق';
    return 'ساخته شده';
  }
}
