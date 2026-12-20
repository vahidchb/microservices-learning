import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { interval, take } from 'rxjs';
import { ApiService } from '../api.service';
import { Dashboard, LedgerTransaction, Order, Payment } from '../models';

// داشبورد بانکی: موجودی حساب، کالاها و موجودی انبار، فرم ثبت سفارش،
// لیست سفارش‌ها با وضعیت Saga، پرداخت‌ها و تراکنش‌های حساب.
@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.css',
})
export class DashboardComponent implements OnInit {
  dashboard: Dashboard | null = null;
  payments: Payment[] = [];
  transactions: LedgerTransaction[] = [];
  selectedAccountId = 1;
  selectedProductId = 1;
  quantity = 1;
  loading = false;
  posting = false;
  error = '';
  // کلید Idempotency فرم فعلی؛ بعد از هر ثبت موفق کلید تازه ساخته می‌شود.
  private idempotencyKey = crypto.randomUUID();

  constructor(private api: ApiService) {}

  ngOnInit() { this.refresh(); }

  refresh() {
    this.loading = true;
    this.error = '';
    this.api.getDashboard().subscribe({
      next: (d) => {
        this.dashboard = d;
        this.loading = false;
        if (d.accounts.length && !d.accounts.some(a => a.id === this.selectedAccountId)) {
          // برای دیدن تراکنش‌ها اول حساب پیش‌فرض انتخاب می‌شود.
          this.selectedAccountId = (d.accounts.find(a => a.defaultAccount) ?? d.accounts[0]).id;
        }
        if (d.products.length && !d.products.some(p => p.id === this.selectedProductId)) {
          this.selectedProductId = d.products[0].id;
        }
        this.loadTransactions();
      },
      error: () => { this.loading = false; this.error = 'داشبورد خوانده نشد'; },
    });
    this.api.getPayments().subscribe({
      next: (list) => (this.payments = list),
      error: () => (this.payments = []),
    });
  }

  loadTransactions() {
    this.api.getTransactions(this.selectedAccountId).subscribe({
      next: (list) => (this.transactions = list),
      error: () => (this.transactions = []),
    });
  }

  placeOrder() {
    if (this.posting) return;
    this.posting = true;
    this.error = '';
    this.api.placeOrder(this.selectedProductId,
        this.quantity, this.idempotencyKey).subscribe({
      next: () => {
        this.posting = false;
        this.idempotencyKey = crypto.randomUUID();
        this.refresh();
        // وضعیت سفارش با Saga عوض می‌شود؛ چند بار تازه می‌کنیم تا نتیجه دیده شود.
        interval(2000).pipe(take(4)).subscribe(() => this.refresh());
      },
      error: () => { this.posting = false; this.error = 'سفارش ثبت نشد'; },
    });
  }

  productName(id: number): string {
    return this.dashboard?.products.find(p => p.id === id)?.name ?? ('کالای ' + id);
  }
  statusFa(status: Order['status']): string {
    if (status === 'CONFIRMED') return 'قطعی شده';
    if (status === 'FAILED') return 'ناموفق';
    return 'در جریان';
  }
  statusClass(status: Order['status']): string {
    if (status === 'CONFIRMED') return 'badge badge-processed';
    if (status === 'FAILED') return 'badge badge-failed';
    return 'badge badge-created';
  }
  money(n: number): string { return n.toLocaleString('fa-IR') + ' تومان'; }
}
