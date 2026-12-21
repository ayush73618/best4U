import { Component, inject, signal } from '@angular/core';
import { ApiService } from '../../../core/services/api.service';
import { Router } from '@angular/router';
import { ApiResponse } from '../../../core/models/api-response.model';
import { AuthService } from '../../../core/auth/auth.service';
import { CheckoutResponse } from '../../../core/models/shop.model';
import { RouterLink } from "@angular/router";
import { InrPipe } from "../../../shared/pipes/inr.pipe";
import { AddressBook } from '../../../shared/components/address-book/address-book';
import { CartService } from '../../../core/services/cart.service';

@Component({
  selector: 'app-checkout',
  standalone: true,
  imports: [InrPipe, RouterLink, AddressBook],
  templateUrl: './checkout.html',
  styleUrl: './checkout.scss',
})
export class Checkout {
  private readonly http = inject(ApiService);
  private readonly router = inject(Router);
  private readonly authService = inject(AuthService);

  protected readonly status = signal<'ready' | 'starting' | 'paying' | 'verifying' | 'soldOut' | 'error'>('ready');
  protected readonly errorMessage = signal<string | null>(null);

    protected readonly cartService = inject(CartService);

  protected readonly addressId = signal<number | null>(null);

  protected startCheckout(): void {
    if (this.status() === 'starting') return;
    if (this.addressId() === null) {
      this.status.set('error');
      this.errorMessage.set('Choose or add a delivery address first.');
      return;
    }
    this.status.set('starting');
    // The coupon applied in the cart (if any); the backend re-checks it.
    this.http.post<ApiResponse<CheckoutResponse>>(`/orders/checkout`, {
      couponCode: this.cartService.couponCode(),
      addressId: this.addressId(),
    }).subscribe({
      next: (res) => {
        // The cart is only cleared after payment is verified.
        this.loadRazorpayScript()
          .then(() => this.openRazorpay(res.data))
          .catch(() => {
            this.status.set('error');
            this.errorMessage.set('Could not load the payment window. Check your connection and retry.');
          });
      },
      error: (err) => {
        this.status.set('error');
        this.errorMessage.set(err.message);
      },
    });
  }

  private loadRazorpayScript(): Promise<void> {
    if (typeof Razorpay !== 'undefined') return Promise.resolve();
    return new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.src = 'https://checkout.razorpay.com/v1/checkout.js';
      script.onload = () => resolve();
      script.onerror = () => reject(new Error('Razorpay script failed to load'));
      document.head.appendChild(script);
    });
  }

  private openRazorpay(checkout: CheckoutResponse): void {
    this.status.set('paying');

    const user = this.authService.currentUser();

    const razorpay = new Razorpay({
      key: checkout.razorpayKeyId,
      amount: Math.round(checkout.amount * 100), // paise
      currency: 'INR',
      order_id: checkout.razorpayOrderId,
      name: 'Best4U',
      description: `Order #${checkout.orderId}`,
      prefill: {
        name: user ? `${user.firstName} ${user.lastName}` : undefined,
        email: user?.email,
      },
      theme: { color: '#0d4f4a' },
      handler: (response) => this.verifyPayment(response),
      modal: {
        ondismiss: () => {
          // Closed without paying: cart is untouched; retry releases the
          // pending order server-side and creates a fresh one.
          this.status.set('error');
          this.errorMessage.set('Payment was cancelled.');
        },
      },
    });

    razorpay.open();
  }

  private verifyPayment(response: RazorpayPaymentResponse): void {
    this.status.set('verifying');

    this.http
      .post<ApiResponse<string>>(`/orders/verify-payment`, {
        razorpayOrderId: response.razorpay_order_id,
        razorpayPaymentId: response.razorpay_payment_id,
        razorpaySignature: response.razorpay_signature,
      })
      .subscribe({
        next: (res) => {
          this.cartService.clear();
          if (res.data === 'REFUND_REQUIRED') {
            this.status.set('soldOut');
          } else {
            this.router.navigateByUrl('/shop/orders');
          }
        },
        error: (err) => {
          this.status.set('error');
          this.errorMessage.set(err.message);
        },
      });
  }

  protected retry(): void {
    this.startCheckout();
  }
}