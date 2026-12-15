import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { interval, take } from 'rxjs';
import { ApiService } from '../api.service';
import { Message } from '../models';

// لیست پیام‌ها + فرم ساخت پیام جدید.
// نکته‌ی آموزشی: بعد از ساخت پیام، وضعیتش اول CREATED است؛ سرویس ۲ با تاخیر
// (از راه RabbitMQ) آن را پردازش می‌کند و PROCESSED می‌شود. برای همین بعد از
// ساخت، چند بار با فاصله‌ی ۲ ثانیه لیست را تازه می‌کنیم تا تغییر وضعیت دیده شود.
@Component({
  selector: 'app-messages',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './messages.html',
  styleUrl: './messages.css',
})
export class MessagesComponent implements OnInit {
  messages: Message[] = [];
  newText = '';
  loading = false;
  posting = false;
  error = '';

  constructor(private api: ApiService) {}

  ngOnInit() {
    this.refresh();
  }

  refresh() {
    this.loading = true;
    this.error = '';
    this.api.getMessages().subscribe({
      next: (list) => {
        this.messages = list;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
        this.error = 'لیست پیام‌ها خوانده نشد';
      },
    });
  }

  post() {
    const text = this.newText.trim();
    if (!text) return;
    this.posting = true;
    this.error = '';
    this.api.createMessage(text).subscribe({
      next: (created) => {
        this.newText = '';
        this.posting = false;
        // پیام تازه را همان لحظه به لیست اضافه می‌کنیم (وضعیت CREATED)، بعد
        // ۴ بار با فاصله‌ی ۲ ثانیه لیست را تازه می‌کنیم تا PROCESSED شدنش دیده شود.
        this.messages = [...this.messages, created];
        interval(2000)
          .pipe(take(4))
          .subscribe(() => this.refresh());
      },
      error: () => {
        this.posting = false;
        this.error = 'پیام ساخته نشد';
      },
    });
  }

  // کلاس برچسب وضعیت — همان سه حالت ساگا (درس ۴)
  statusClass(status: Message['status']): string {
    if (status === 'PROCESSED') return 'badge badge-processed';
    if (status === 'FAILED') return 'badge badge-failed';
    return 'badge badge-created';
  }

  // متن فارسی وضعیت، برای اینکه کاربر لازم نباشد انگلیسی بخواند
  statusFa(status: Message['status']): string {
    if (status === 'PROCESSED') return 'پردازش شده';
    if (status === 'FAILED') return 'ناموفق';
    return 'ساخته شده';
  }
}
