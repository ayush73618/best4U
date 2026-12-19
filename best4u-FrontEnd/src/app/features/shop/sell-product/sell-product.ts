import { Component, OnInit, signal } from '@angular/core';
import { ApiService } from '../../../core/services/api.service';
import { Router } from '@angular/router';
import { ApiResponse } from '../../../core/models/api-response.model';
import { Category } from '../../../core/models/shop.model';
import { FileDropzone } from '../../../shared/components/file-dropzone/file-dropzone';

@Component({
  selector: 'app-sell-product',
  standalone: true,
  imports: [FileDropzone],
  templateUrl: './sell-product.html',
  styleUrl: './sell-product.scss',
})
export class SellProduct implements OnInit {
  protected readonly categories = signal<Category[]>([]);
  protected readonly images = signal<File[]>([]);
  protected readonly imagePreviews = signal<string[]>([]);

  protected readonly name = signal('');
  protected readonly description = signal('');
  protected readonly price = signal('');
  protected readonly stockQuantity = signal('');
  protected readonly categoryId = signal('');
  protected readonly taxPercent = signal('');
  protected readonly discountPercent = signal('');

  // Products can be sold as-is, or with options (e.g. size/colour) that each
  // have their own price and stock.
  protected readonly hasVariants = signal(false);
  protected readonly variants = signal<{ name: string; price: string; stock: string }[]>([]);

  protected readonly errorMessage = signal<string | null>(null);
  protected readonly submitting = signal(false);
  protected readonly submitted = signal(false);

  constructor(private http: ApiService, private router: Router) {}

  ngOnInit(): void {
    this.http.get<ApiResponse<Category[]>>(`/categories`).subscribe((res) => {
      this.categories.set(res.data);
    });
  }

  protected onNameInput(v: string) { this.name.set(v); }
  protected onDescriptionInput(v: string) { this.description.set(v); }
  protected onPriceInput(v: string) { this.price.set(v); }
  protected onStockInput(v: string) { this.stockQuantity.set(v); }
  protected onCategoryChange(v: string) { this.categoryId.set(v); }

  protected toggleVariants(on: boolean): void {
    this.hasVariants.set(on);
    if (on && this.variants().length === 0) this.addVariant();
  }
  protected addVariant(): void {
    this.variants.update((list) => [...list, { name: '', price: '', stock: '' }]);
  }
  protected removeVariant(index: number): void {
    this.variants.update((list) => list.filter((_, i) => i !== index));
  }
  protected setVariantField(index: number, field: 'name' | 'price' | 'stock', value: string): void {
    this.variants.update((list) => list.map((v, i) => (i === index ? { ...v, [field]: value } : v)));
  }

    protected onImagesSelected(files: File[]): void {
    const combined = [...this.images(), ...files];
    this.images.set(combined);
    this.imagePreviews.set(combined.map((f) => URL.createObjectURL(f)));
  }

  protected removeImage(index: number): void {
    const updated = this.images().filter((_, i) => i !== index);
    this.images.set(updated);
    this.imagePreviews.set(updated.map((f) => URL.createObjectURL(f)));
  }

  protected submit(): void {
    const priceNum = Number(this.price());
    const stockNum = Number(this.stockQuantity());
    const discountNum = this.discountPercent() === '' ? 0 : Number(this.discountPercent());
    const taxNum = this.taxPercent() === '' ? null : Number(this.taxPercent());

    if (!this.name().trim()) { this.errorMessage.set('Product name is required.'); return; }
    if (!this.hasVariants()) {
      if (!Number.isFinite(priceNum) || priceNum <= 0) { this.errorMessage.set('Enter a valid price.'); return; }
      if (this.stockQuantity() === '' || !Number.isFinite(stockNum) || stockNum < 0) { this.errorMessage.set('Enter a valid stock quantity.'); return; }
    } else {
      const list = this.variants();
      if (list.length === 0) { this.errorMessage.set('Add at least one option.'); return; }
      for (const v of list) {
        if (!v.name.trim() || !(Number(v.price) > 0) || v.stock === '' || !(Number(v.stock) >= 0)) {
          this.errorMessage.set('Every option needs a name, a price above 0 and a stock of 0 or more.');
          return;
        }
      }
    }
    if (!Number.isFinite(discountNum) || discountNum < 0 || discountNum > 90) { this.errorMessage.set('Sale discount must be between 0 and 90.'); return; }
    if (taxNum !== null && (!Number.isFinite(taxNum) || taxNum < 0 || taxNum > 100)) { this.errorMessage.set('Tax must be between 0 and 100.'); return; }
    if (!this.categoryId()) { this.errorMessage.set('Select a category.'); return; }
    if (this.images().length === 0) { this.errorMessage.set('Add at least one product image.'); return; }

    const productPayload: Record<string, unknown> = {
      name: this.name(),
      description: this.description(),
      categoryId: Number(this.categoryId()),
      discountPercent: discountNum,
      taxPercent: taxNum,
    };
    if (this.hasVariants()) {
      productPayload['variants'] = this.variants().map((v) => ({
        name: v.name.trim(),
        price: Number(v.price),
        stockQuantity: Number(v.stock),
      }));
    } else {
      productPayload['price'] = priceNum;
      productPayload['stockQuantity'] = stockNum;
    }

    const formData = new FormData();
    formData.append('product', new Blob([JSON.stringify(productPayload)], { type: 'application/json' }));
    this.images().forEach((file) => formData.append('images', file));

    this.submitting.set(true);
    this.errorMessage.set(null);

    this.http.post<ApiResponse<unknown>>(`/products`, formData).subscribe({
      next: () => {
        this.submitting.set(false);
        this.submitted.set(true);
      },
      error: (err) => {
        this.submitting.set(false);
        this.errorMessage.set(err.message);
      },
    });
  }

  protected goToMyListings(): void {
    this.router.navigateByUrl('/seller/listings');
  }
}