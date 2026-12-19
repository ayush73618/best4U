import { Injectable, inject } from '@angular/core';
import { AuthService } from '../auth/auth.service';
import { AuthModalService } from '../auth/auth-modal.service';
import { CartService } from './cart.service';
import { ToastService } from './toast.service';
import { Product } from '../models/shop.model';

/** "Add to cart" straight from a product card (products with options go through the product page). */
@Injectable({ providedIn: 'root' })
export class QuickAddService {
  private readonly auth = inject(AuthService);
  private readonly modal = inject(AuthModalService);
  private readonly cart = inject(CartService);
  private readonly toast = inject(ToastService);

  add(product: Product): void {
    if (!this.auth.isAuthenticated()) {
      this.modal.open('login');
      return;
    }
    this.cart.addOrUpdateItem(product.id, 1).subscribe({
      error: (err) => this.toast.error(err.message ?? 'Could not add to cart.'),
    });
  }
}
