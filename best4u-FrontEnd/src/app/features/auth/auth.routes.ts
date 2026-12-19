import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { AuthModalService } from '../../core/auth/auth-modal.service';

// Sign-in and registration live in the modal; old links to these URLs open it over the home page.
const openModal = (mode: 'login' | 'register'): CanActivateFn => () => {
  inject(AuthModalService).open(mode);
  return inject(Router).parseUrl('/');
};

export const AUTH_ROUTES: Routes = [
  { path: 'login', canActivate: [openModal('login')], children: [] },
  { path: 'register', canActivate: [openModal('register')], children: [] },
  { path: 'forgot-password', title: 'Forgot password · Best4U', loadComponent: () => import('./password/forgot-password').then((m) => m.ForgotPassword) },
  { path: 'reset-password', title: 'Reset password · Best4U', loadComponent: () => import('./password/reset-password').then((m) => m.ResetPassword) },
  { path: 'verify-email', title: 'Confirm email · Best4U', loadComponent: () => import('./password/verify-email').then((m) => m.VerifyEmail) },
];
