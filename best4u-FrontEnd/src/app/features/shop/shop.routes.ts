import { Routes } from '@angular/router';
import { shopperGuard } from '../../core/guards/shopper.guard';

export const SHOP_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () => import('./shop-shell/shop-shell').then((m) => m.ShopShell),
    children: [
      { path: '', loadComponent: () => import('./product-list/product-list').then((m) => m.ProductList) },
      { path: 'products/:id', loadComponent: () => import('./product-detail/product-detail').then((m) => m.ProductDetail) },
      { path: 'cart', canActivate: [shopperGuard], loadComponent: () => import('./cart/cart').then((m) => m.Cart) },
      { path: 'checkout', canActivate: [shopperGuard], loadComponent: () => import('./checkout/checkout').then((m) => m.Checkout) },
      { path: 'orders', canActivate: [shopperGuard], loadComponent: () => import('./orders/orders').then((m) => m.Orders) },
      { path: 'orders/:id', canActivate: [shopperGuard], loadComponent: () => import('./order-detail/order-detail').then((m) => m.OrderDetail) },
      { path: 'coupons', redirectTo: '/seller/coupons' },
      { path: 'delivery-settings', redirectTo: '/seller/delivery' },
      { path: 'sell', redirectTo: '/seller/new' },
      { path: 'my-listings', redirectTo: '/seller/listings' },
    ],
  },
];