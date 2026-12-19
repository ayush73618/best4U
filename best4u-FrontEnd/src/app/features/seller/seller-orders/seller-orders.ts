import { InrPipe } from "../../../shared/pipes/inr.pipe";
import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { ApiService } from '../../../core/services/api.service';
import { ApiResponse } from '../../../core/models/api-response.model';
import { Order, Page } from '../../../core/models/shop.model';
import { ToastService } from '../../../core/services/toast.service';

// Paid orders that contain this seller's products (only their own lines are returned).
@Component({
  selector: 'app-seller-orders',
  standalone: true,
  imports: [InrPipe, DatePipe],
  templateUrl: './seller-orders.html',
  styleUrl: '../../shop/my-listings/my-listings.scss',
})
export class SellerOrders implements OnInit {
  private readonly http = inject(ApiService);
  private readonly toast = inject(ToastService);

  protected readonly orders = signal<Order[]>([]);
  protected readonly loading = signal(true);

  ngOnInit(): void {
    this.load();
  }

  private load(): void {
    this.http.get<ApiResponse<Page<Order>>>('/seller/orders?size=50').subscribe({
      next: (res) => {
        this.orders.set(res.data.content);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  protected advance(order: Order): void {
    const step = order.status === 'PAID' ? 'ship' : 'deliver';
    this.http.put<ApiResponse<void>>(`/seller/orders/${order.id}/${step}`, {}).subscribe({
      next: () => {
        this.toast.success(step === 'ship' ? 'Marked as shipped.' : 'Marked as delivered.');
        this.load();
      },
      error: (err: Error) => this.toast.error(err.message),
    });
  }

  protected lineTotal(order: Order): number {
    return order.items.reduce((sum, i) => sum + i.priceAtPurchase * i.quantity, 0);
  }
}
