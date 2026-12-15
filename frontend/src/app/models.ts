// مدل‌های داده — همان قرارداد JSON که سرویس‌ها برمی‌گردانند (درس ۳).
// اگر سرویس فیلدی اضافه کند، اینجا هم باید اضافه شود؛ وگرنه TypeScript خطا نمی‌دهد
// ولی مقدار آن فیلد در قالب دیده نمی‌شود.

// پیام — همان Message سرویس ۱ (درس ۱ و ۴)
export interface Message {
  id: number;
  text: string;
  wordCount: number;
  charCount: number;
  createdAt: string;
  // وضعیت ساگا: CREATED یعنی ساخته شده، PROCESSED یعنی سرویس ۲ پردازشش کرد،
  // FAILED یعنی پردازش خراب شد و جبران انجام شد.
  status: 'CREATED' | 'PROCESSED' | 'FAILED';
}

// جواب لاگین — فقط یک توکن برمی‌گردد (درس ۵)
export interface LoginResponse {
  token: string;
}

// گزارش — همان Report سرویس ۳ (درس ۳ و ۴)
export interface Report {
  totalMessages: number;
  totalWords: number;
  averageWords: number;
  processedMessages: number;
  failedMessages: number;
  inSync: boolean;
  messages: Message[];
}
