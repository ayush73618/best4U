import { InrPipe } from "../../../shared/pipes/inr.pipe";
import { Component, OnInit, inject, signal } from "@angular/core";
import { CommonModule } from "@angular/common";
import { ApiService } from "../../../core/services/api.service";
import { ActivatedRoute, RouterLink } from "@angular/router";
import { ApiResponse } from "../../../core/models/api-response.model";
import { Order, OrderItem } from "../../../core/models/shop.model";
import { ImageService } from "../../../core/services/image.service";
import { EmptyState } from "../../../shared/components/empty-state/empty-state";
import { Skeleton } from "../../../shared/components/skeleton/skeleton";
import { statusLabel } from "../../../shared/utilities/order-status";

const TRACK_STEPS = ["PAID", "SHIPPED", "DELIVERED"];

@Component({
  selector: "app-order-detail",
  standalone: true,
  imports: [InrPipe, CommonModule, RouterLink, EmptyState, Skeleton],
  templateUrl: "./order-detail.html",
  styleUrl: "./order-detail.scss",
})
export class OrderDetail implements OnInit {
  private readonly http = inject(ApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly imageService = inject(ImageService);

  protected readonly order = signal<Order | null>(null);
  protected readonly loading = signal(true);
  protected readonly notFound = signal(false);

  protected readonly steps = TRACK_STEPS;
  protected readonly statusLabel = statusLabel;

  ngOnInit(): void {
    this.route.paramMap.subscribe((params) => {
      const id = params.get("id");
      this.loading.set(true);
      this.notFound.set(false);
      this.http
        .get<ApiResponse<Order>>(`/orders/${id}`)
        .subscribe({
          next: (res) => {
            this.order.set(res.data);
            this.loading.set(false);
          },
          error: () => {
            this.order.set(null);
            this.notFound.set(true);
            this.loading.set(false);
          },
        });
    });
  }

  protected imageFor(item: OrderItem): string {
    return this.imageService.resolveFirst(
      item.imageUrl ? [item.imageUrl] : [],
      "/placeholder-product.svg",
    );
  }

  // The tracker only applies once an order has been paid for.
  protected isTrackable(status: string): boolean {
    return TRACK_STEPS.includes(status);
  }

  // A step is "done" once the order has moved past it.
  protected isDone(orderStatus: string, step: string): boolean {
    // The last step counts as done once reached.
    return TRACK_STEPS.indexOf(orderStatus) > TRACK_STEPS.indexOf(step) || (orderStatus === 'DELIVERED' && step === 'DELIVERED');
  }

  // Uses the delivery estimate saved with the order; says nothing if the
  // seller had not set one.
  protected nextStep(order: Order): string | null {
    const eta =
      order.etaMinDays != null && order.etaMaxDays != null
        ? order.etaMinDays === order.etaMaxDays
          ? `${order.etaMinDays} days`
          : `${order.etaMinDays}–${order.etaMaxDays} days`
        : null;
    if (order.status === "PAID") {
      return eta
        ? `Your order will be shipped soon. Estimated delivery: ${eta}.`
        : "Your order will be shipped soon.";
    }
    if (order.status === "SHIPPED") {
      return eta ? `Estimated delivery: ${eta}.` : "Your order is on its way.";
    }
    return null;
  }
}
