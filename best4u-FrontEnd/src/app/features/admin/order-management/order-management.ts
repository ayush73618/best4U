import { InrPipe } from "../../../shared/pipes/inr.pipe";
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ToastService } from '../../../core/services/toast.service';
import { CommonModule } from '@angular/common';
import { ApiService } from '../../../core/services/api.service';
import { ApiResponse } from '../../../core/models/api-response.model';
import { Order, Page } from '../../../core/models/shop.model';

@Component({
  selector: 'app-order-management',
  standalone: true,
  imports: [InrPipe, CommonModule],
  templateUrl: './order-management.html',
  styleUrl: './order-management.scss',
})
export class OrderManagement implements OnInit {
    private readonly toast = inject(ToastService);
  protected readonly orders = signal<Order[]>([]);
  protected readonly loading = signal(true);
  protected readonly query = signal("");
  protected readonly status = signal("");
  protected readonly statuses = ["PENDING", "PAID", "SHIPPED", "DELIVERED", "CANCELLED", "REFUND_REQUIRED", "REFUNDED"];
  protected readonly visible = computed(() => {
    const q = this.query().trim().replace(/^#/, "");
    return this.orders().filter(
      (o) => (!this.status() || o.status === this.status()) &&
        (!q || String(o.id).includes(q) || o.items.some((i) => i.productName.toLowerCase().includes(q.toLowerCase()))));
  });

  constructor(private http: ApiService) {}

  ngOnInit(): void {
    this.load();
  }

  private load(): void {
    this.http
      .get<ApiResponse<Page<Order>>>(
        `/admin/orders?size=50`
      )
      .subscribe((res) => {
        this.orders.set(res.data.content);
        this.loading.set(false);
      });
  }

  protected ship(orderId: number): void {
    this.http
      .put<ApiResponse<void>>(
        `/admin/orders/${orderId}/ship`,
        {}
      )
      .subscribe(() => this.load());
  }

  protected deliver(orderId: number): void {
    this.http
      .put<ApiResponse<void>>(
        `/admin/orders/${orderId}/deliver`,
        {}
      )
      .subscribe(() => this.load());
  }

  protected refund(orderId: number): void {
    if (!confirm(`Refund order #${orderId} in full through Razorpay? This cannot be undone.`)) return;
    this.http
      .post<ApiResponse<void>>(`/admin/orders/${orderId}/refund`, {})
      .subscribe({
        next: () => {
          this.toast.success(`Order #${orderId} refunded.`);
          this.load();
        },
        error: (err: Error) => this.toast.error(err.message),
      });
  }

  protected canRefund(status: string): boolean {
    return status === 'PAID' || status === 'REFUND_REQUIRED';
  }

  protected canShip(status: string): boolean {
    return status === 'PAID';
  }

  protected canDeliver(status: string): boolean {
    return status === 'SHIPPED';
  }
}