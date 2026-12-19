import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApiService } from '../../../core/services/api.service';
import { ApiResponse } from '../../../core/models/api-response.model';
import { AuthService } from '../../../core/auth/auth.service';
import { InrPipe } from '../../pipes/inr.pipe';
import { Icon } from '../icon/icon';

interface Tile {
  key: string;
  label: string;
  icon: string;
  link: string;
  money?: boolean;
  warn?: boolean;
  hint: string;
}

const SELLER_TILES: Tile[] = [
  { key: 'ordersToShip', label: 'Orders to ship', icon: 'truck', link: '/seller/orders', warn: true, hint: 'Paid and waiting for you' },
  { key: 'revenue30d', label: 'Revenue, last 30 days', icon: 'wallet', link: '/seller/orders', money: true, hint: 'From paid orders' },
  { key: 'orders30d', label: 'Orders, last 30 days', icon: 'box', link: '/seller/orders', hint: 'Paid orders with your items' },
  { key: 'products', label: 'Your products', icon: 'tag', link: '/seller/listings', hint: 'Listed in your shop' },
  { key: 'lowStock', label: 'Low stock', icon: 'alert', link: '/seller/listings', warn: true, hint: '5 or fewer left' },
  { key: 'pendingProducts', label: 'Awaiting review', icon: 'clipboard', link: '/seller/listings', hint: 'Waiting for admin approval' },
];

const ADMIN_TILES: Tile[] = [
  { key: 'pendingSellers', label: 'Seller applications', icon: 'users', link: '/admin/sellers', warn: true, hint: 'Waiting for a decision' },
  { key: 'pendingProducts', label: 'Listings to review', icon: 'clipboard', link: '/admin/products', warn: true, hint: 'New products from sellers' },
  { key: 'ordersToShip', label: 'Orders to ship', icon: 'truck', link: '/admin/orders', hint: 'Paid, not yet shipped' },
  { key: 'needsRefund', label: 'Refunds needed', icon: 'alert', link: '/admin/orders', warn: true, hint: 'Paid after stock ran out' },
  { key: 'ordersToday', label: 'Orders today', icon: 'box', link: '/admin/orders', hint: 'Paid orders since midnight' },
  { key: 'revenue30d', label: 'Revenue, last 30 days', icon: 'wallet', link: '/admin/orders', money: true, hint: 'From paid orders' },
  { key: 'products', label: 'Live products', icon: 'tag', link: '/admin/products', hint: 'Approved and on sale' },
];

/** Landing page of a portal: headline numbers plus shortcuts. `kind` comes from the route data. */
@Component({
  selector: 'app-portal-dashboard',
  standalone: true,
  imports: [RouterLink, InrPipe, Icon],
  template: `
    <header class="dash__head">
      <h1>{{ greeting() }}</h1>
      <p>{{ kind === 'admin' ? "Here's what needs attention across Best4U." : "Here's how your shop is doing." }}</p>
    </header>

    @if (failed()) {
    <p class="dash__error" role="alert">We couldn't load the numbers. <button class="btn btn--ghost btn--sm" type="button" (click)="load()">Try again</button></p>
    } @else {
    <div class="dash__grid">
      @for (t of tiles; track t.key) {
      <a class="dash__tile" [class.dash__tile--warn]="t.warn && value(t) > 0" [routerLink]="t.link">
        <span class="dash__icon"><app-icon [name]="t.icon" [size]="20" /></span>
        <span class="dash__label">{{ t.label }}</span>
        <strong class="dash__value">
          @if (stats() === null) { <span class="dash__skeleton"></span> }
          @else if (t.money) { {{ value(t) | inr }} }
          @else { {{ value(t) }} }
        </strong>
        <span class="dash__hint">{{ t.hint }}</span>
      </a>
      }
    </div>
    }

    @if (kind === 'seller') {
    <div class="dash__actions">
      <a class="btn btn--cta" routerLink="/seller/new"><app-icon name="plus" [size]="16" /> List a new product</a>
      <a class="btn btn--ghost" routerLink="/seller/orders">View orders</a>
    </div>
    }
  `,
  styleUrl: './portal-dashboard.scss',
})
export class PortalDashboard implements OnInit {
  private readonly http = inject(ApiService);
  private readonly auth = inject(AuthService);
  protected readonly kind = inject(ActivatedRoute).snapshot.data['kind'] as 'seller' | 'admin';
  protected readonly tiles = this.kind === 'admin' ? ADMIN_TILES : SELLER_TILES;
  protected readonly stats = signal<Record<string, number> | null>(null);
  protected readonly failed = signal(false);

  protected greeting(): string {
    return `Welcome back, ${this.auth.currentUser()?.firstName ?? ''}`.trim();
  }

  protected value(t: Tile): number {
    return Number(this.stats()?.[t.key] ?? 0);
  }

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.failed.set(false);
    this.http.get<ApiResponse<Record<string, number>>>(`/${this.kind}/stats`).subscribe({
      next: (res) => this.stats.set(res.data),
      error: () => this.failed.set(true),
    });
  }
}
