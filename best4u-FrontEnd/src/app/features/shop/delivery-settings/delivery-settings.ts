import { Component, OnInit, inject, signal } from "@angular/core";
import { ApiService } from "../../../core/services/api.service";
import { ActivatedRoute } from "@angular/router";
import { ApiResponse } from "../../../core/models/api-response.model";
import { DeliverySettings } from "../../../core/models/shop.model";
import { ToastService } from "../../../core/services/toast.service";

// One form, two audiences: a seller edits their own delivery terms
// (/shop/delivery-settings); an admin edits the store default used for
// products that have no seller (route data: scope = 'admin').
@Component({
  selector: "app-delivery-settings",
  standalone: true,
  templateUrl: "./delivery-settings.html",
  styleUrl: "./delivery-settings.scss",
})
export class DeliverySettingsPage implements OnInit {
  private readonly http = inject(ApiService);
  private readonly toastService = inject(ToastService);
  private readonly isAdminScope =
    inject(ActivatedRoute).snapshot.data["scope"] === "admin";

  private readonly url = this.isAdminScope
    ? `/admin/delivery-settings/default`
    : `/delivery-settings/mine`;

  protected readonly title = this.isAdminScope
    ? "Store default delivery & tax"
    : "Delivery & tax settings";
  protected readonly intro = this.isAdminScope
    ? "Used for sellers who haven't set their own, and for products with no seller."
    : "Applies to your products. Customers see these in their cart and orders.";

  protected readonly fee = signal("0");
  protected readonly defaultTax = signal("");
  protected readonly threshold = signal("");
  protected readonly minDays = signal("");
  protected readonly maxDays = signal("");

  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  ngOnInit(): void {
    this.http.get<ApiResponse<DeliverySettings>>(this.url).subscribe({
      next: (res) => {
        this.apply(res.data);
        this.loading.set(false);
      },
      error: (err: Error) => {
        this.errorMessage.set(err.message);
        this.loading.set(false);
      },
    });
  }

  protected save(): void {
    const fee = Number(this.fee());
    if (this.fee() === "" || !Number.isFinite(fee) || fee < 0) {
      this.errorMessage.set("Enter a delivery fee of 0 or more.");
      return;
    }
    const threshold = this.threshold() === "" ? null : Number(this.threshold());
    if (threshold !== null && (!Number.isFinite(threshold) || threshold < 0)) {
      this.errorMessage.set("Free delivery amount cannot be negative.");
      return;
    }
    const min = this.minDays() === "" ? null : Number(this.minDays());
    const max = this.maxDays() === "" ? null : Number(this.maxDays());
    if ((min === null) !== (max === null)) {
      this.errorMessage.set("Enter both minimum and maximum days, or leave both empty.");
      return;
    }
    if (min !== null && max !== null && (min < 1 || max < 1 || min > max)) {
      this.errorMessage.set("Days must be 1 or more, and minimum cannot exceed maximum.");
      return;
    }

    const tax = this.defaultTax() === "" ? null : Number(this.defaultTax());
    if (tax !== null && (!Number.isFinite(tax) || tax < 0 || tax > 100)) {
      this.errorMessage.set("Default tax must be between 0 and 100.");
      return;
    }

    this.saving.set(true);
    this.errorMessage.set(null);
    this.http
      .put<ApiResponse<DeliverySettings>>(this.url, {
        deliveryFee: fee,
        freeDeliveryThreshold: threshold,
        minDays: min,
        maxDays: max,
        defaultTaxPercent: tax,
      })
      .subscribe({
        next: (res) => {
          this.apply(res.data);
          this.saving.set(false);
          this.toastService.success("Delivery settings saved.");
        },
        error: (err: Error) => {
          this.saving.set(false);
          this.errorMessage.set(err.message);
        },
      });
  }

  private apply(s: DeliverySettings): void {
    this.fee.set(String(s.deliveryFee ?? 0));
    this.threshold.set(s.freeDeliveryThreshold == null ? "" : String(s.freeDeliveryThreshold));
    this.minDays.set(s.minDays == null ? "" : String(s.minDays));
    this.maxDays.set(s.maxDays == null ? "" : String(s.maxDays));
    this.defaultTax.set(s.defaultTaxPercent == null ? "" : String(s.defaultTaxPercent));
  }
}
