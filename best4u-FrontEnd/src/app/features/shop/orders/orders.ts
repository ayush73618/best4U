import { InrPipe } from "../../../shared/pipes/inr.pipe";
import { Component, OnInit, inject, signal } from "@angular/core";
import { CommonModule } from "@angular/common";
import { ApiService } from "../../../core/services/api.service";
import { RouterLink } from "@angular/router";
import { ApiResponse } from "../../../core/models/api-response.model";
import { Order, OrderItem, Page } from "../../../core/models/shop.model";
import { ImageService } from "../../../core/services/image.service";
import { EmptyState } from "../../../shared/components/empty-state/empty-state";
import { Skeleton } from "../../../shared/components/skeleton/skeleton";
import { statusLabel } from "../../../shared/utilities/order-status";

@Component({
  selector: "app-orders",
  standalone: true,
  imports: [InrPipe, CommonModule, EmptyState, Skeleton, RouterLink],
  templateUrl: "./orders.html",
  styleUrl: "./orders.scss",
})
export class Orders implements OnInit {
  private readonly http = inject(ApiService);
  private readonly imageService = inject(ImageService);

  protected readonly orders = signal<Order[]>([]);
  protected readonly loading = signal(true);
  protected readonly failed = signal(false);

  protected readonly statusLabel = statusLabel;

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.failed.set(false);
    this.http
      .get<ApiResponse<Page<Order>>>(`/orders`)
      .subscribe({
        next: (res) => {
          this.orders.set(res.data.content);
          this.loading.set(false);
        },
        error: () => {
          this.failed.set(true);
          this.loading.set(false);
        },
      });
  }

  protected imageFor(item: OrderItem | undefined): string {
    return this.imageService.resolveFirst(
      item?.imageUrl ? [item.imageUrl] : [],
      "/placeholder-product.svg",
    );
  }
}
