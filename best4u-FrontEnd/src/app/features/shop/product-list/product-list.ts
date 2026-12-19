import { Component, computed, inject, signal } from "@angular/core";
import { ApiService } from "../../../core/services/api.service";
import { takeUntilDestroyed } from "@angular/core/rxjs-interop";
import { ActivatedRoute, Router } from "@angular/router";
import { catchError, map, of, switchMap, tap } from "rxjs";
import { ApiResponse } from "../../../core/models/api-response.model";
import { Category, Page, Product } from "../../../core/models/shop.model";
import { QuickAddService } from "../../../core/services/quick-add.service";
import { EmptyState } from "../../../shared/components/empty-state/empty-state";
import { ProductCard } from "../../../shared/components/product-card/product-card";
import { Skeleton } from "../../../shared/components/skeleton/skeleton";
import { Icon } from "../../../shared/components/icon/icon";

const PAGE_SIZE = 24;

const SORTS: { value: string; label: string }[] = [
  { value: "createdAt,desc", label: "Newest first" },
  { value: "price,asc", label: "Price: low to high" },
  { value: "price,desc", label: "Price: high to low" },
  { value: "name,asc", label: "Name: A to Z" },
];

@Component({
  selector: "app-product-list",
  standalone: true,
  imports: [EmptyState, Skeleton, ProductCard, Icon],
  templateUrl: "./product-list.html",
  styleUrl: "./product-list.scss",
})
export class ProductList {
  private readonly http = inject(ApiService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly quickAdd = inject(QuickAddService);

  protected readonly SORTS = SORTS;
  protected readonly products = signal<Product[]>([]);
  protected readonly categories = signal<Category[]>([]);
  protected readonly loading = signal(true);
  protected readonly failed = signal(false);
  protected readonly page = signal(0);
  protected readonly totalPages = signal(0);
  protected readonly total = signal(0);
  protected readonly filtersOpen = signal(false);

  // Current filter state, mirrored from the URL so links and the back button work.
  protected readonly params = signal<Record<string, string>>({});
  protected readonly search = computed(() => this.params()["search"] ?? "");
  protected readonly categoryId = computed(() => this.params()["categoryId"] ?? "");
  protected readonly sort = computed(() => this.params()["sort"] ?? "createdAt,desc");
  protected readonly inStock = computed(() => this.params()["inStock"] === "true");
  protected readonly onSale = computed(() => this.params()["onSale"] === "true");
  protected readonly minPrice = signal("");
  protected readonly maxPrice = signal("");

  protected readonly title = computed(() => {
    if (this.search()) return `Results for "${this.search()}"`;
    const c = this.categories().find((x) => String(x.id) === this.categoryId());
    if (c) return c.name;
    return this.onSale() ? "Deals" : "All products";
  });
  protected readonly activeFilterCount = computed(
    () => ["minPrice", "maxPrice", "inStock", "onSale", "categoryId"].filter((k) => !!this.params()[k]).length,
  );

  constructor() {
    this.http.get<ApiResponse<Category[]>>("/categories").subscribe({
      next: (res) => this.categories.set(res.data),
      error: () => {},
    });

    // switchMap cancels the in-flight request when the query changes, so a
    // slow older response can never overwrite a newer one.
    this.route.queryParamMap
      .pipe(
        tap((qp) => {
          const flat: Record<string, string> = {};
          qp.keys.forEach((k) => (flat[k] = qp.get(k) ?? ""));
          this.params.set(flat);
          this.minPrice.set(flat["minPrice"] ?? "");
          this.maxPrice.set(flat["maxPrice"] ?? "");
          this.loading.set(true);
          this.failed.set(false);
        }),
        switchMap((qp) => {
          const page = Math.max(0, Number(qp.get("page") ?? 0) || 0);
          const query = new URLSearchParams({ size: String(PAGE_SIZE), page: String(page) });
          for (const key of ["categoryId", "search", "minPrice", "maxPrice", "inStock", "onSale"]) {
            const v = qp.get(key);
            if (v) query.set(key, v);
          }
          query.set("sort", qp.get("sort") ?? "createdAt,desc");
          return this.http.get<ApiResponse<Page<Product>>>(`/products?${query}`).pipe(
            map((res) => res.data),
            catchError(() => {
              this.failed.set(true);
              return of(null);
            }),
          );
        }),
        takeUntilDestroyed(),
      )
      .subscribe((data) => {
        this.products.set(data?.content ?? []);
        this.page.set(data?.number ?? 0);
        this.totalPages.set(data?.totalPages ?? 0);
        this.total.set(data?.totalElements ?? 0);
        this.loading.set(false);
      });
  }

  /** Merges changes into the URL; any filter change goes back to page 1. */
  protected update(changes: Record<string, string | null>, keepPage = false): void {
    const next: Record<string, string | null> = { ...changes };
    if (!keepPage) next["page"] = null;
    this.router.navigate([], { queryParams: next, queryParamsHandling: "merge" });
  }

  protected applyPrice(): void {
    this.update({ minPrice: this.minPrice() || null, maxPrice: this.maxPrice() || null });
  }

  protected clearAll(): void {
    this.router.navigate([], { queryParams: { search: this.search() || null } });
    this.filtersOpen.set(false);
  }

  protected retry(): void {
    this.update({ r: String(Date.now()) }, true);
  }

  protected goTo(page: number): void {
    this.update({ page: String(page) }, true);
    window.scrollTo({ top: 0 });
  }

  protected add(product: Product): void {
    this.quickAdd.add(product);
  }
}
