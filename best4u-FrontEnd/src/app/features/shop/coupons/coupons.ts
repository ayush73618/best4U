import { InrPipe } from "../../../shared/pipes/inr.pipe";
import { Component, OnInit, inject, signal } from "@angular/core";
import { DatePipe } from "@angular/common";
import { ApiService } from "../../../core/services/api.service";
import { ActivatedRoute } from "@angular/router";
import { ApiResponse } from "../../../core/models/api-response.model";
import { Coupon } from "../../../core/models/shop.model";
import { ToastService } from "../../../core/services/toast.service";

// One page, two audiences: a seller manages coupons for their own products
// (/shop/coupons); an admin manages store-wide coupons (route data:
// scope = 'admin'). The backend enforces who may touch which coupon.
@Component({
  selector: "app-coupons",
  standalone: true,
  imports: [InrPipe, DatePipe],
  templateUrl: "./coupons.html",
  styleUrl: "./coupons.scss",
})
export class CouponsPage implements OnInit {
  private readonly http = inject(ApiService);
  private readonly toastService = inject(ToastService);
  private readonly isAdminScope =
    inject(ActivatedRoute).snapshot.data["scope"] === "admin";

  private readonly url = this.isAdminScope
    ? `/admin/coupons`
    : `/coupons/mine`;

  protected readonly title = this.isAdminScope ? "Store-wide coupons" : "My coupons";
  protected readonly intro = this.isAdminScope
    ? "These codes discount any items in a customer's cart."
    : "These codes discount only your products in a customer's cart.";

  protected readonly coupons = signal<Coupon[]>([]);
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  // Form state. editingId = null means "create".
  protected readonly editingId = signal<number | null>(null);
  protected readonly code = signal("");
  protected readonly type = signal<"PERCENT" | "FLAT">("PERCENT");
  protected readonly value = signal("");
  protected readonly minOrder = signal("");
  protected readonly maxDiscount = signal("");
  protected readonly expires = signal(""); // yyyy-MM-dd
  protected readonly usageLimit = signal("");
  protected readonly active = signal(true);

  ngOnInit(): void {
    this.load();
  }

  private load(): void {
    this.http.get<ApiResponse<Coupon[]>>(this.url).subscribe({
      next: (res) => {
        this.coupons.set(res.data);
        this.loading.set(false);
      },
      error: (err: Error) => {
        this.errorMessage.set(err.message);
        this.loading.set(false);
      },
    });
  }

  protected edit(c: Coupon): void {
    this.editingId.set(c.id);
    this.code.set(c.code);
    this.type.set(c.type);
    this.value.set(String(c.value));
    this.minOrder.set(c.minOrderAmount == null ? "" : String(c.minOrderAmount));
    this.maxDiscount.set(c.maxDiscount == null ? "" : String(c.maxDiscount));
    this.expires.set(c.expiresAt ? c.expiresAt.slice(0, 10) : "");
    this.usageLimit.set(c.usageLimit == null ? "" : String(c.usageLimit));
    this.active.set(c.active);
    this.errorMessage.set(null);
  }

  protected resetForm(): void {
    this.editingId.set(null);
    this.code.set("");
    this.type.set("PERCENT");
    this.value.set("");
    this.minOrder.set("");
    this.maxDiscount.set("");
    this.expires.set("");
    this.usageLimit.set("");
    this.active.set(true);
    this.errorMessage.set(null);
  }

  protected save(): void {
    const value = Number(this.value());
    if (!this.code().trim()) {
      this.errorMessage.set("Enter a code.");
      return;
    }
    if (this.value() === "" || !Number.isFinite(value) || value <= 0) {
      this.errorMessage.set("Enter a value above 0.");
      return;
    }
    if (this.type() === "PERCENT" && value > 100) {
      this.errorMessage.set("A percentage can't be more than 100.");
      return;
    }

    const payload = {
      code: this.code().trim(),
      type: this.type(),
      value,
      minOrderAmount: this.minOrder() === "" ? null : Number(this.minOrder()),
      maxDiscount:
        this.type() === "PERCENT" && this.maxDiscount() !== ""
          ? Number(this.maxDiscount())
          : null,
      // Valid through the end of the chosen day.
      expiresAt: this.expires() ? new Date(`${this.expires()}T23:59:59`).toISOString() : null,
      usageLimit: this.usageLimit() === "" ? null : Number(this.usageLimit()),
      active: this.active(),
    };

    this.saving.set(true);
    this.errorMessage.set(null);
    const id = this.editingId();
    const request = id
      ? this.http.put<ApiResponse<Coupon>>(`${this.url}/${id}`, payload)
      : this.http.post<ApiResponse<Coupon>>(this.url, payload);
    request.subscribe({
      next: () => {
        this.saving.set(false);
        this.toastService.success(id ? "Coupon saved." : "Coupon created.");
        this.resetForm();
        this.load();
      },
      error: (err: Error) => {
        this.saving.set(false);
        this.errorMessage.set(err.message);
      },
    });
  }

  protected remove(c: Coupon): void {
    this.http.delete<ApiResponse<void>>(`${this.url}/${c.id}`).subscribe({
      next: () => {
        this.toastService.success("Coupon deleted.");
        if (this.editingId() === c.id) this.resetForm();
        this.load();
      },
      error: (err: Error) => this.toastService.error(err.message),
    });
  }

  protected describe(c: Coupon): string {
    return c.type === "PERCENT" ? `${c.value}% off` : `₹${c.value} off`;
  }
}
