import { InrPipe } from "../../../shared/pipes/inr.pipe";
import { Component, OnInit, computed, inject, signal } from "@angular/core";
import { Router, RouterLink } from "@angular/router";
import { ApiService } from "../../../core/services/api.service";
import { DecimalPipe } from "@angular/common";
import { ApiResponse } from "../../../core/models/api-response.model";
import { CartService } from "../../../core/services/cart.service";
import { ImageService } from "../../../core/services/image.service";
import { ToastService } from "../../../core/services/toast.service";
import {
  CartItem,
  DeliveryGroup,
  Page,
  Product,
} from "../../../core/models/shop.model";
import { EmptyState } from "../../../shared/components/empty-state/empty-state";

// A seller's items together with that seller's delivery terms.
interface CartGroup {
  key: string;
  sellerName: string | null;
  delivery: DeliveryGroup | null;
  items: CartItem[];
}

@Component({
  selector: "app-cart",
  standalone: true,
  imports: [InrPipe, RouterLink, DecimalPipe, EmptyState],
  templateUrl: "./cart.html",
  styleUrl: "./cart.scss",
})
export class Cart implements OnInit {
  protected readonly cartService = inject(CartService);
  protected readonly imageService = inject(ImageService);
  private readonly toastService = inject(ToastService);
  private readonly http = inject(ApiService);
  private readonly router = inject(Router);

  // Disables the steppers while a change is in flight so quick clicks
  // can't send overlapping updates.
  protected readonly busy = signal(false);
  protected readonly couponInput = signal("");
  private readonly allProducts = signal<Product[]>([]);

  // Items grouped by seller, using the backend's delivery calculation. If
  // the summary couldn't be loaded, everything shows as one plain group.
  protected readonly groups = computed<CartGroup[]>(() => {
    const items = this.cartService.items();
    const summary = this.cartService.summary();
    if (!summary) {
      return items.length
        ? [{ key: "all", sellerName: null, delivery: null, items }]
        : [];
    }
    return summary.groups
      .map((g) => ({
        key: String(g.sellerId ?? "store"),
        sellerName: g.sellerName,
        delivery: g,
        items: items.filter((i) => g.itemIds.includes(i.id)),
      }))
      .filter((g) => g.items.length > 0);
  });

  // A few products to browse next, never ones already in the cart.
  protected readonly recommendations = computed<Product[]>(() => {
    const inCart = new Set(this.cartService.items().map((i) => i.productId));
    return this.allProducts()
      .filter((p) => !inCart.has(p.id) && p.inStock)
      .slice(0, 4);
  });

  ngOnInit(): void {
    this.cartService.loadCart();
    this.http
      .get<ApiResponse<Page<Product>>>(
        `/products?size=8&sort=createdAt,desc`,
      )
      .subscribe({
        next: (res) => this.allProducts.set(res.data.content),
        error: () => {}, // recommendations are optional
      });
  }

  protected changeQuantity(item: CartItem, delta: number): void {
    const quantity = item.quantity + delta;
    if (quantity < 1 || this.busy()) return;
    this.busy.set(true);
    this.cartService
      .addOrUpdateItem(item.productId, quantity, {
        silent: true,
        variantId: item.variantId,
      })
      .subscribe({
        next: () => this.busy.set(false),
        error: (err: Error) => {
          this.busy.set(false);
          this.toastService.error(err.message);
        },
      });
  }

  protected applyCoupon(): void {
    if (!this.couponInput().trim()) return;
    this.cartService.applyCoupon(this.couponInput());
  }

  protected removeCoupon(): void {
    this.couponInput.set("");
    this.cartService.removeCoupon();
  }

  protected removeItem(itemId: number): void {
    if (this.busy()) return;
    this.busy.set(true);
    this.cartService.removeItem(itemId).subscribe({
      next: () => this.busy.set(false),
      error: (err: Error) => {
        this.busy.set(false);
        this.toastService.error(err.message);
      },
    });
  }

  protected goToCheckout(): void {
    this.router.navigateByUrl("/shop/checkout");
  }

  protected imageFor(item: CartItem): string {
    return this.imageService.resolveFirst(
      item.imageUrl ? [item.imageUrl] : [],
      "/placeholder-product.svg",
    );
  }

  protected productImage(product: Product): string {
    return this.imageService.resolveFirst(
      product.imageUrls,
      "/placeholder-product.svg",
    );
  }

  // Share of the free-delivery threshold already reached, 0-100.
  protected progress(d: DeliveryGroup): number {
    if (!d.freeDeliveryThreshold) return 0;
    return Math.min(100, Math.round((d.subtotal / d.freeDeliveryThreshold) * 100));
  }

  protected etaText(min: number | null, max: number | null): string | null {
    if (min == null || max == null) return null;
    return min === max ? `${min} days` : `${min}–${max} days`;
  }
}
