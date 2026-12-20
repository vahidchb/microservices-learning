// مدل‌های داده — همان قرارداد JSON سرویس‌های بانکی (درس ۸).
export interface Account {
  id: number; username: string; ownerName: string; accountNumber: string;
  balance: number; defaultAccount: boolean;
}
export interface LedgerTransaction {
  id: number; accountId: number; type: 'DEBIT' | 'CREDIT'; amount: number;
  balanceAfter: number; description: string; createdAt: string;
}
export interface Product {
  id: number; name: string; price: number; availableStock: number; reservedStock: number;
}
export interface Order {
  id: number; username: string; productId: number; quantity: number; totalAmount: number;
  status: 'PENDING' | 'CONFIRMED' | 'FAILED'; failureReason: string | null; createdAt: string;
}
export interface Payment {
  id: number; orderId: number; username: string; accountId: number | null; amount: number;
  status: 'PENDING' | 'COMPLETED' | 'FAILED'; failureReason: string | null; createdAt: string;
}
export interface Dashboard {
  accounts: Account[]; products: Product[]; orders: Order[];
  confirmedOrders: number; failedOrders: number;
}
// جواب UAA به درخواست توکن (درس ۷) — قرارداد استاندارد OAuth2/OIDC
export interface TokenResponse {
  access_token: string; id_token?: string; token_type: string; expires_in: number; scope: string;
}
