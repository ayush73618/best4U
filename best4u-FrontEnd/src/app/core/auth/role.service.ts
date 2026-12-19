import { Injectable, computed, inject } from '@angular/core';
import { AuthService } from './auth.service';

/** One place that decides which experience a signed-in account gets. */
@Injectable({ providedIn: 'root' })
export class RoleService {
  private readonly auth = inject(AuthService);

  readonly isAdmin = computed(() => this.auth.currentUser()?.roles.includes('ADMIN') ?? false);
  readonly isSeller = computed(() => {
    const u = this.auth.currentUser();
    return !!u && !this.isAdmin() && (u.roles.includes('SELLER') || u.sellerStatus === 'APPROVED');
  });
  /** Admins and approved sellers work in a portal and do not shop. */
  readonly isPortalUser = computed(() => this.isAdmin() || this.isSeller());
  /** Where the logo and redirects send a portal user. */
  readonly homePath = computed(() => (this.isAdmin() ? '/admin' : this.isSeller() ? '/seller' : '/'));
}
