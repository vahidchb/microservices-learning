import { Injectable } from '@angular/core';
import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Account, Dashboard, LedgerTransaction, Order, Payment } from './models';

// تنها جایی که آدرس API نوشته شده — همه‌ی درخواست‌ها از گیت‌وی می‌گذرند.
const API_BASE = 'http://localhost:8080';

@Injectable({ providedIn: 'root' })
export class ApiService {
  constructor(private http: HttpClient) {}

  // داشبورد تجمیعی از order-service: حساب‌ها + کالاها + سفارش‌ها
  getDashboard() {
    return this.http.get<Dashboard>(`${API_BASE}/order/report/dashboard`);
  }
  getAccounts() {
    return this.http.get<Account[]>(`${API_BASE}/account/accounts`);
  }
  getTransactions(accountId: number) {
    return this.http.get<LedgerTransaction[]>(`${API_BASE}/account/accounts/${accountId}/transactions`);
  }
  getPayments() {
    return this.http.get<Payment[]>(`${API_BASE}/payment/payments`);
  }
  // ثبت سفارش با Idempotency-Key: اگر کاربر دوبار کلیک کند یا درخواست تکرار شود،
  // همان کلید فرستاده می‌شود و سفارش دوم ساخته نمی‌شود.
  // فقط کالا و تعداد فرستاده می‌شود؛ صاحب سفارش از توکن خوانده می‌شود و
  // پرداخت از حساب پیش‌فرض او انجام می‌شود.
  placeOrder(productId: number, quantity: number, idempotencyKey: string) {
    const headers = new HttpHeaders({ 'Idempotency-Key': idempotencyKey });
    return this.http.post<Order>(`${API_BASE}/order/orders`,
      { productId, quantity }, { headers });
  }
}
