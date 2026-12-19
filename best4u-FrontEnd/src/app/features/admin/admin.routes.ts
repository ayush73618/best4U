import { Routes } from '@angular/router';
import { adminGuard } from '../../core/guards/admin.guard';

export const ADMIN_ROUTES: Routes = [
  {
    path: '',
    canActivate: [adminGuard],
    loadComponent: () =>
      import('./admin-shell/admin-shell').then((m) => m.AdminShell),
    children: [
      { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
      {
        path: 'dashboard',
        title: 'Admin dashboard · Best4U',
        data: { kind: 'admin' },
        loadComponent: () =>
          import('../../shared/components/portal-dashboard/portal-dashboard').then((m) => m.PortalDashboard),
      },
      {
        path: 'sellers',
        loadComponent: () =>
          import('./seller-queue/seller-queue').then((m) => m.SellerQueue),
      },
      {
        path: 'products',
        loadComponent: () =>
          import('./product-queue/product-queue').then((m) => m.ProductQueue),
      },
      {
        path: 'delivery',
        data: { scope: 'admin' },
        loadComponent: () =>
          import('../shop/delivery-settings/delivery-settings').then(
            (m) => m.DeliverySettingsPage
          ),
      },
      {
        path: 'coupons',
        data: { scope: 'admin' },
        loadComponent: () =>
          import('../shop/coupons/coupons').then((m) => m.CouponsPage),
      },
      {
        path: 'orders',
        loadComponent: () =>
          import('./order-management/order-management').then(
            (m) => m.OrderManagement
          ),
      },
    ],
  },
];