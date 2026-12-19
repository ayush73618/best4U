import { Component, OnDestroy, OnInit, computed, inject, signal } from "@angular/core";
import { ApiService } from "../../core/services/api.service";
import { Reveal, FadeImage } from "../../shared/directives/reveal.directive";
import { RouterLink } from "@angular/router";
import { ApiResponse } from "../../core/models/api-response.model";
import { AuthService } from "../../core/auth/auth.service";
import { RoleService } from "../../core/auth/role.service";
import { BrandRegistryService } from "../../core/services/brand-registry.service";
import { ImageService } from "../../core/services/image.service";
import { QuickAddService } from "../../core/services/quick-add.service";
import { Category, Page, Product } from "../../core/models/shop.model";
import { ProductCard } from "../../shared/components/product-card/product-card";
import { Icon } from "../../shared/components/icon/icon";

const BRAND_ICON: Record<string, string> = {
  bt4u: "tools",
  bm4u: "wallet",
  bw4u: "clipboard",
  bd4u: "box",
  bc4u: "settings",
  btr4u: "plane",
};

interface Slide {
  eyebrow: string;
  title: string;
  text: string;
  cta: string;
  link: string;
  query?: Record<string, string | number | boolean>;
  tone: "teal" | "amber" | "plum";
  image?: string;
}

@Component({
  selector: "app-home",
  standalone: true,
  imports: [RouterLink, ProductCard, Icon, Reveal, FadeImage],
  templateUrl: "./home.html",
  styleUrl: "./home.scss",
})
export class Home implements OnInit, OnDestroy {
  protected readonly registry = inject(BrandRegistryService);
  protected readonly authService = inject(AuthService);
  protected readonly roles = inject(RoleService);
  private readonly http = inject(ApiService);
  private readonly images = inject(ImageService);
  private readonly quickAdd = inject(QuickAddService);

  protected readonly deals = signal<Product[]>([]);
  protected readonly newest = signal<Product[]>([]);
  protected readonly budget = signal<Product[]>([]);
  protected readonly categoryTiles = signal<{ id: number; name: string; image: string }[]>([]);
  protected readonly failed = signal(false);
  protected readonly loading = signal(true);

  protected readonly slideIndex = signal(0);
  private slideImages = signal<string[]>([]);
  protected readonly slides = computed<Slide[]>(() => {
    const img = this.slideImages();
    return [
      { eyebrow: "Limited-time offers", title: "Big savings on everyday essentials", text: "Hand-picked deals from trusted sellers, with free delivery on larger baskets.", cta: "Shop deals", link: "/shop", query: { onSale: true }, tone: "teal", image: img[0] },
      { eyebrow: "Just landed", title: "New arrivals, every week", text: "Be the first to see the latest products added by our sellers.", cta: "See what's new", link: "/shop", tone: "amber", image: img[1] },
      { eyebrow: "For sellers", title: "Sell on Best4U and reach more customers", text: "List your products, manage orders and get paid securely from one seller centre.", cta: "Start selling", link: "/sell", tone: "plum", image: img[2] },
    ];
  });
  private timer?: ReturnType<typeof setInterval>;
  protected readonly paused = signal(false);

  protected readonly trust = [
    { icon: "truck", title: "Reliable delivery", text: "Seller-managed shipping with clear delivery estimates" },
    { icon: "shield", title: "Secure payments", text: "Pay safely with Razorpay: UPI, cards and netbanking" },
    { icon: "refresh", title: "Easy returns", text: "Hassle-free returns on eligible items" },
    { icon: "tag", title: "Honest prices", text: "Tax and delivery shown before you pay" },
  ];

  protected iconFor(id: string): string {
    return BRAND_ICON[id] ?? "grid";
  }

  protected readonly utilityBrands = computed(() =>
    this.registry.brands.filter((b) => b.umbrella !== "shopping" && b.status === "active"),
  );

  ngOnInit(): void {
    this.load();
    this.timer = setInterval(() => {
      if (!this.paused()) this.next();
    }, 6500);
  }

  ngOnDestroy(): void {
    clearInterval(this.timer);
  }

  protected load(): void {
    this.failed.set(false);
    this.loading.set(true);
    const get = (q: string, set: (p: Product[]) => void) =>
      this.http.get<ApiResponse<Page<Product>>>(`/products?${q}`).subscribe({
        next: (res) => {
          set(res.data.content);
          this.loading.set(false);
        },
        error: () => {
          this.failed.set(true);
          this.loading.set(false);
        },
      });
    get("size=8&onSale=true&sort=createdAt,desc", (p) => this.deals.set(p));
    get("size=8&sort=createdAt,desc", (p) => {
      this.newest.set(p);
      this.slideImages.set(p.slice(0, 3).map((x) => this.images.resolveFirst(x.imageUrls, "")));
    });
    get("size=8&maxPrice=500&inStock=true&sort=price,asc", (p) => this.budget.set(p));
    this.loadCategoryTiles();
  }

  private loadCategoryTiles(): void {
    this.http.get<ApiResponse<Category[]>>(`/categories`).subscribe({
      next: (res) => {
        res.data.forEach((c) =>
          this.http.get<ApiResponse<Page<Product>>>(`/products?categoryId=${c.id}&size=1&sort=createdAt,desc`).subscribe({
            next: (r) => {
              const product = r.data.content[0];
              if (!product) return;
              this.categoryTiles.update((tiles) =>
                [...tiles, { id: c.id, name: c.name, image: this.images.resolveFirst(product.imageUrls, "/placeholder-product.svg") }].sort((a, b) => a.id - b.id),
              );
            },
            error: () => {},
          }),
        );
      },
      error: () => {},
    });
  }

  protected go(i: number): void {
    this.slideIndex.set((i + this.slides().length) % this.slides().length);
  }
  protected next(): void {
    this.go(this.slideIndex() + 1);
  }
  protected prev(): void {
    this.go(this.slideIndex() - 1);
  }

  protected add(product: Product): void {
    this.quickAdd.add(product);
  }
}
