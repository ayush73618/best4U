import { Routes } from '@angular/router';
import { sellerGuard } from '../../core/guards/seller.guard';

export const SELLER_ROUTES: Routes = [
  {
    path: '',
    canActivate: [sellerGuard],
    loadComponent: () => import('./seller-shell/seller-shell').then((m) => m.SellerShell),
    children: [
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
      { path: 'dashboard', title: 'Seller dashboard · Best4U', data: { kind: 'seller' }, loadComponent: () => import('../../shared/components/portal-dashboard/portal-dashboard').then((m) => m.PortalDashboard) },
      { path: 'listings', title: 'My listings · Best4U', loadComponent: () => import('../shop/my-listings/my-listings').then((m) => m.MyListings) },
      { path: 'new', title: 'List a product · Best4U', loadComponent: () => import('../shop/sell-product/sell-product').then((m) => m.SellProduct) },
      { path: 'orders', title: 'Orders received · Best4U', loadComponent: () => import('./seller-orders/seller-orders').then((m) => m.SellerOrders) },
      { path: 'coupons', title: 'Coupons · Best4U', loadComponent: () => import('../shop/coupons/coupons').then((m) => m.CouponsPage) },
      { path: 'delivery', title: 'Delivery & tax · Best4U', loadComponent: () => import('../shop/delivery-settings/delivery-settings').then((m) => m.DeliverySettingsPage) },
    ],
  },
];
