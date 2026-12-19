import {
  Injectable,
  computed,
  inject,
  signal,
  type Signal,
} from "@angular/core";
import { ApiService } from "./api.service";
import { tap } from "rxjs";
import { ApiResponse } from "../models/api-response.model";
import { AuthService } from "../auth/auth.service";
import { CartItem, CartSummary } from "../models/shop.model";
import { ToastService } from "./toast.service";

// Single source of truth for cart state across the whole app - ShopShell's
// badge, the Cart page, and every "Add to cart" button all read/write
// through this instead of each independently calling ApiService with no
// way to notify each other of a change.
@Injectable({ providedIn: "root" })
export class CartService {
  private readonly http = inject(ApiService);
  private readonly authService = inject(AuthService);
  private readonly toastService = inject(ToastService);
  private readonly baseUrl = `/cart`;

  readonly items = signal<CartItem[]>([]);
  // Total quantity across all lines (3 of one product + 4 of another = 7),
  // which is what the header badge and the cart headings show.
  readonly itemCount: Signal<number> = computed<number>(() =>
    this.items().reduce((sum, i) => sum + i.quantity, 0),
  );
  readonly total: Signal<number> = computed<number>(() =>
    this.items().reduce((sum, i) => sum + i.lineTotal, 0),
  );

  // Delivery fees, per-seller groups and the final total, calculated by the
  // backend (the same calculation checkout uses).
  readonly summary = signal<CartSummary | null>(null);

  // Coupon code the customer typed in the cart. The backend decides whether
  // it works (summary().couponError says why not); checkout sends it too.
  readonly couponCode = signal<string | null>(null);

  applyCoupon(code: string): void {
    this.couponCode.set(code.trim() || null);
    this.loadCart();
  }

  removeCoupon(): void {
    this.couponCode.set(null);
    this.loadCart();
  }

  loadCart(): void {
    if (!this.authService.isAuthenticated()) {
      this.items.set([]);
      this.summary.set(null);
      this.couponCode.set(null);
      return;
    }
    this.http.get<ApiResponse<CartItem[]>>(this.baseUrl).subscribe({
      next: (res) => this.items.set(res.data),
      error: () => this.items.set([]),
    });
    const coupon = this.couponCode();
    const summaryUrl = coupon
      ? `${this.baseUrl}/summary?coupon=${encodeURIComponent(coupon)}`
      : `${this.baseUrl}/summary`;
    this.http.get<ApiResponse<CartSummary>>(summaryUrl).subscribe({
      next: (res) => this.summary.set(res.data),
      error: () => this.summary.set(null),
    });
  }

  // silent: skip the "Added to cart!" toast, for quantity changes made on
  // the cart page itself. variantId: required for products with options.
  addOrUpdateItem(
    productId: number,
    quantity: number,
    options?: { silent?: boolean; variantId?: number | null },
  ) {
    return this.http
      .post<
        ApiResponse<CartItem>
      >(`${this.baseUrl}/items`, { productId, variantId: options?.variantId ?? null, quantity })
      .pipe(
        tap(() => {
          this.loadCart();
          if (!options?.silent) this.toastService.success("Added to cart!");
        }),
      );
  }

  removeItem(itemId: number) {
    return this.http
      .delete<ApiResponse<void>>(`${this.baseUrl}/items/${itemId}`)
      .pipe(tap(() => this.loadCart()));
  }

  clear(): void {
    this.items.set([]);
    this.summary.set(null);
    this.couponCode.set(null);
  }
}
