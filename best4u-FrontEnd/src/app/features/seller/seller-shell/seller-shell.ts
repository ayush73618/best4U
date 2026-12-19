import { Component } from '@angular/core';
import { PortalShell, PortalNavItem } from '../../../shared/components/portal-shell/portal-shell';

// Seller centre: only seller tools, no storefront browsing or cart.
@Component({
  selector: 'app-seller-shell',
  standalone: true,
  imports: [PortalShell],
  template: `<app-portal-shell title="Seller centre" [items]="items" />`,
})
export class SellerShell {
  protected readonly items: PortalNavItem[] = [
    { label: 'Dashboard', path: 'dashboard', icon: 'chart' },
    { label: 'My listings', path: 'listings', icon: 'tag' },
    { label: 'List a product', path: 'new', icon: 'plus' },
    { label: 'Orders received', path: 'orders', icon: 'box' },
    { label: 'Coupons', path: 'coupons', icon: 'percent' },
    { label: 'Delivery & tax', path: 'delivery', icon: 'truck' },
  ];
}
