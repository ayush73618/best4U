import { Component } from '@angular/core';
import { PortalShell, PortalNavItem } from '../../../shared/components/portal-shell/portal-shell';

@Component({
  selector: 'app-admin-shell',
  standalone: true,
  imports: [PortalShell],
  template: `<app-portal-shell title="Admin console" [items]="items" />`,
})
export class AdminShell {
  protected readonly items: PortalNavItem[] = [
    { label: 'Dashboard', path: 'dashboard', icon: 'chart' },
    { label: 'Seller applications', path: 'sellers', icon: 'users' },
    { label: 'Product listings', path: 'products', icon: 'clipboard' },
    { label: 'Orders', path: 'orders', icon: 'box' },
    { label: 'Delivery & tax defaults', path: 'delivery', icon: 'truck' },
    { label: 'Coupons', path: 'coupons', icon: 'percent' },
  ];
}
