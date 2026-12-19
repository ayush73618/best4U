import { InrPipe } from "../../../shared/pipes/inr.pipe";
import { Component, OnInit, computed, inject, signal } from "@angular/core";
import { DecimalPipe } from "@angular/common";
import { ApiService } from "../../../core/services/api.service";
import { ActivatedRoute, RouterLink } from "@angular/router";
import { ApiResponse } from "../../../core/models/api-response.model";
import { AuthService } from "../../../core/auth/auth.service";
import { RoleService } from "../../../core/auth/role.service";
import { AuthModalService } from "../../../core/auth/auth-modal.service";
import { ImageService } from "../../../core/services/image.service";
import { CartService } from "../../../core/services/cart.service";
import { ToastService } from "../../../core/services/toast.service";
import { Page, Product } from "../../../core/models/shop.model";
import { ProductCard } from "../../../shared/components/product-card/product-card";
import { QuickAddService } from "../../../core/services/quick-add.service";
import { Stars } from "../../../shared/components/stars/stars";
import { Icon } from "../../../shared/components/icon/icon";
import { Skeleton } from "../../../shared/components/skeleton/skeleton";

const FALLBACK = "/placeholder-product.svg";

@Component({
  selector: "app-product-detail",
  standalone: true,
  imports: [DecimalPipe, RouterLink, Skeleton, Stars, Icon, InrPipe, ProductCard],
  templateUrl: "./product-detail.html",
  styleUrl: "./product-detail.scss",
})
export class ProductDetail implements OnInit {
  private readonly http = inject(ApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly authService = inject(AuthService);
  protected readonly roles = inject(RoleService);
  private readonly authModalService = inject(AuthModalService);
  private readonly imageService = inject(ImageService);
  private readonly cartService = inject(CartService);
  private readonly toastService = inject(ToastService);

  protected readonly product = signal<Product | null>(null);
  protected readonly loading = signal(true);
  protected readonly related = signal<Product[]>([]);
  private readonly quickAdd = inject(QuickAddService);
  protected addRelated(p: Product): void {
    this.quickAdd.add(p);
  }
  protected readonly quantity = signal(1);
  protected readonly adding = signal(false);
  protected readonly emiOpen = signal(false);
  protected readonly rating = signal<{
    averageRating: number;
    reviewCount: number;
    canReview: boolean;
  } | null>(null);
  protected readonly reviews = signal<
    {
      id: number;
      rating: number;
      comment: string | null;
      reviewerName: string;
      createdAt: string;
    }[]
  >([]);
  protected readonly reviewsLoading = signal(false);
  protected readonly reviewRating = signal(5);
  protected readonly reviewComment = signal("");
  protected readonly submittingReview = signal(false);

  // Gallery
  protected readonly galleryImages = signal<string[]>([]);
  protected readonly activeIndex = signal(0);
  protected readonly activeImage = computed(
    () => this.galleryImages()[this.activeIndex()] ?? FALLBACK,
  );

  // EMI options at 12% p.a. — same formula as BM4U's EMI calculator
  protected readonly emiOptions = computed(() => {
    const price = this.currentPrice();
    if (!price || price < 1000) return [];
    const rate = 0.12 / 12;
    return [3, 6, 9, 12].map((months) => {
      const emi =
        (price * rate * Math.pow(1 + rate, months)) /
        (Math.pow(1 + rate, months) - 1);
      return { months, emi: Math.round(emi) };
    });
  });

  ngOnInit(): void {
    // The route is reused when moving between products, so follow the id.
    this.route.paramMap.subscribe((params) => this.load(params.get("id")));
  }

  private load(id: string | null): void {
    this.loading.set(true);
    this.quantity.set(1);
    this.activeIndex.set(0);
    this.related.set([]);
    window.scrollTo({ top: 0 });
    this.http
      .get<ApiResponse<Product>>(`/products/${id}`)
      .subscribe({
        next: (res) => {
          this.product.set(res.data);
          // Start on the first option that is in stock.
          this.selectedVariantId.set(
            res.data.variants.find((v) => v.inStock)?.id ?? null,
          );
          this.galleryImages.set(
            this.imageService.resolveAll(res.data.imageUrls, FALLBACK),
          );
          this.loadReviews(res.data.id);
          this.http.get<ApiResponse<Product[]>>(`/products/${res.data.id}/related?limit=5`).subscribe({
            next: (r) => this.related.set(r.data),
            error: () => {},
          });
          this.loading.set(false);
        },
        error: () => this.loading.set(false),
      });
  }

  private swipeX = 0;

  protected swipeStart(event: TouchEvent): void {
    this.swipeX = event.changedTouches[0].clientX;
  }

  protected swipeEnd(event: TouchEvent): void {
    const dx = event.changedTouches[0].clientX - this.swipeX;
    if (Math.abs(dx) < 40 || this.galleryImages().length < 2) return;
    if (dx < 0) this.nextImage(); else this.prevImage();
  }

  protected selectImage(index: number): void {
    this.activeIndex.set(index);
  }

  protected prevImage(): void {
    const total = this.galleryImages().length;
    this.activeIndex.update((i) => (i - 1 + total) % total);
  }

  protected nextImage(): void {
    const total = this.galleryImages().length;
    this.activeIndex.update((i) => (i + 1) % total);
  }

  // Variants: the chosen option decides the price and stock shown.
  protected readonly selectedVariantId = signal<number | null>(null);
  protected readonly selectedVariant = computed(
    () =>
      this.product()?.variants.find((v) => v.id === this.selectedVariantId()) ??
      null,
  );
  protected readonly currentPrice = computed(
    () => this.selectedVariant()?.price ?? this.product()?.price ?? 0,
  );
  protected readonly currentListPrice = computed(
    () => this.selectedVariant()?.listPrice ?? this.product()?.listPrice ?? 0,
  );
  protected readonly currentStock = computed(
    () => this.selectedVariant()?.stockQuantity ?? this.product()?.stockQuantity ?? 0,
  );

  protected selectVariant(id: number): void {
    this.selectedVariantId.set(id);
    this.quantity.set(1);
  }

  protected onQuantityInput(value: string): void {
    const n = Number(value);
    this.quantity.set(Number.isFinite(n) && n >= 1 ? n : 1);
  }

  protected addToCart(): void {
    if (!this.authService.isAuthenticated()) {
      this.authModalService.open("login");
      return;
    }
    const product = this.product();
    if (!product) return;

    if (product.variants.length > 0 && !this.selectedVariant()) {
      this.toastService.error("Please choose an option first.");
      return;
    }

    this.adding.set(true);
    this.cartService
      .addOrUpdateItem(product.id, this.quantity(), {
        variantId: this.selectedVariant()?.id ?? null,
      })
      .subscribe({
      next: () => {
        this.adding.set(false);
      },
      error: (err) => {
        this.adding.set(false);
        this.toastService.error(err.message ?? "Could not add to cart.");
      },
    });
  }

  protected get stockLabel(): string {
    const qty = this.currentStock();
    if (qty === 0) return "Out of stock";
    if (qty <= 5) return `Only ${qty} left!`;
    return `${qty} in stock`;
  }

  protected get stockClass(): string {
    const qty = this.currentStock();
    if (qty === 0) return "product-detail__stock--out";
    if (qty <= 5) return "product-detail__stock--low";
    return "product-detail__stock--ok";
  }

  // Load rating + reviews after product loads
  // Add to ngOnInit, after product is fetched:
  private loadReviews(productId: number): void {
    this.http
      .get<
        ApiResponse<{
          averageRating: number;
          reviewCount: number;
          canReview: boolean;
        }>
      >(`/products/${productId}/reviews/rating`)
      .subscribe((res) => this.rating.set(res.data));

    this.reviewsLoading.set(true);
    this.http
      .get<
        ApiResponse<
          Page<{
            id: number;
            rating: number;
            comment: string | null;
            reviewerName: string;
            createdAt: string;
          }>
        >
      >(`/products/${productId}/reviews?size=10`)
      .subscribe((res) => {
        this.reviews.set(res.data.content);
        this.reviewsLoading.set(false);
      });
  }

  protected submitReview(): void {
    const product = this.product();
    if (!product) return;
    this.submittingReview.set(true);
    this.http
      .post<
        ApiResponse<unknown>
      >(`/products/${product.id}/reviews`, { rating: this.reviewRating(), comment: this.reviewComment() })
      .subscribe({
        next: () => {
          this.submittingReview.set(false);
          this.toastService.success("Review submitted!");
          this.loadReviews(product.id);
        },
        error: (err) => {
          this.submittingReview.set(false);
          this.toastService.error(err.message ?? "Could not submit review.");
        },
      });
  }

  protected starsFor(n: number): string {
    const rounded = Math.round(n);
    return "★".repeat(rounded) + "☆".repeat(5 - rounded);
  }
}
