import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../auth/auth.service';
import { AuthModalService } from '../auth/auth-modal.service';
import { RoleService } from '../auth/role.service';

/** Cart, checkout and "my orders" are for shoppers; admins and sellers use their portal. */
export const shopperGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const roles = inject(RoleService);
  if (!auth.isAuthenticated()) {
    inject(AuthModalService).open('login', state.url);
    return false;
  }
  if (roles.isPortalUser()) {
    inject(Router).navigateByUrl(roles.homePath());
    return false;
  }
  return true;
};
