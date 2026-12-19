import { InrPipe } from "../../../shared/pipes/inr.pipe";
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { ApiService } from '../../../core/services/api.service';
import { RouterLink } from '@angular/router';
import { ApiResponse } from '../../../core/models/api-response.model';
import { Page, Product } from '../../../core/models/shop.model';
import { DecimalPipe } from '@angular/common';
import { ImageService } from '../../../core/services/image.service';
import { ToastService } from '../../../core/services/toast.service';

interface VariantEdit {
  id: number;
  name: string;
  price: string;
  stock: string;
}

@Component({
  selector: 'app-my-listings',
  standalone: true,
  imports: [InrPipe, RouterLink],
  templateUrl: './my-listings.html',
  styleUrl: './my-listings.scss',
})
export class MyListings implements OnInit {
  protected readonly products = signal<Product[]>([]);
  protected readonly loading = signal(true);

  // add to constructor/inject:
private readonly imageService = inject(ImageService);
  private readonly toastService = inject(ToastService);

  // Which listing's pricing panel is open, and its form values.
  protected readonly query = signal("");
  protected readonly visible = computed(() => {
    const q = this.query().trim().toLowerCase();
    return q ? this.products().filter((p) => p.name.toLowerCase().includes(q)) : this.products();
  });
  protected readonly editingId = signal<number | null>(null);
  protected readonly editPrice = signal('');
  protected readonly editStock = signal('');
  protected readonly editDiscount = signal('');
  protected readonly editTax = signal('');
  protected readonly editVariants = signal<VariantEdit[]>([]);
  protected readonly saving = signal(false);
  protected readonly editError = signal<string | null>(null);

  constructor(private http: ApiService) {}

  ngOnInit(): void {
    this.http.get<ApiResponse<Page<Product>>>(`/products/mine`).subscribe((res) => {
      this.products.set(res.data.content);
      this.loading.set(false);
    });
  }

  protected imageFor(product: Product): string {
  return this.imageService.resolveFirst(
    product.imageUrls,
    '/placeholder-product.svg'
  );
}

  protected startEdit(product: Product): void {
    this.editingId.set(product.id);
    this.editError.set(null);
    this.editPrice.set(String(product.listPrice));
    this.editStock.set(String(product.stockQuantity));
    this.editDiscount.set(product.discountPercent ? String(product.discountPercent) : '');
    this.editTax.set(String(product.taxPercent));
    this.editVariants.set(
      product.variants.map((v) => ({
        id: v.id,
        name: v.name,
        price: String(v.listPrice),
        stock: String(v.stockQuantity),
      })),
    );
  }

  protected cancelEdit(): void {
    this.editingId.set(null);
  }

  protected setVariantField(id: number, field: 'price' | 'stock', value: string): void {
    this.editVariants.update((list) => list.map((v) => (v.id === id ? { ...v, [field]: value } : v)));
  }

  protected save(product: Product): void {
    const discount = this.editDiscount() === '' ? 0 : Number(this.editDiscount());
    const tax = Number(this.editTax());
    if (!Number.isFinite(discount) || discount < 0 || discount > 90) {
      this.editError.set('Sale discount must be between 0 and 90.');
      return;
    }
    if (this.editTax() === '' || !Number.isFinite(tax) || tax < 0 || tax > 100) {
      this.editError.set('Tax must be between 0 and 100.');
      return;
    }

    const payload: Record<string, unknown> = { discountPercent: discount, taxPercent: tax };

    if (product.variants.length > 0) {
      const edits = this.editVariants();
      for (const v of edits) {
        if (!(Number(v.price) > 0) || !(Number(v.stock) >= 0) || v.stock === '') {
          this.editError.set(`Check price and stock for "${v.name}".`);
          return;
        }
      }
      payload['variants'] = edits.map((v) => ({
        id: v.id,
        price: Number(v.price),
        stockQuantity: Number(v.stock),
      }));
    } else {
      if (!(Number(this.editPrice()) > 0) || !(Number(this.editStock()) >= 0) || this.editStock() === '') {
        this.editError.set('Enter a valid price and stock.');
        return;
      }
      payload['price'] = Number(this.editPrice());
      payload['stockQuantity'] = Number(this.editStock());
    }

    this.saving.set(true);
    this.editError.set(null);
    this.http
      .patch<ApiResponse<Product>>(`/products/${product.id}`, payload)
      .subscribe({
        next: (res) => {
          this.products.update((list) => list.map((p) => (p.id === product.id ? res.data : p)));
          this.saving.set(false);
          this.editingId.set(null);
          this.toastService.success('Listing updated.');
        },
        error: (err: Error) => {
          this.saving.set(false);
          this.editError.set(err.message);
        },
      });
  }
}
