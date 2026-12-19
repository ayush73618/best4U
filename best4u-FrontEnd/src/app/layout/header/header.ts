import {
  Component,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from "@angular/core";
import { NavigationEnd, Router, RouterLink } from "@angular/router";
import { filter } from "rxjs";
import { ApiService } from "../../core/services/api.service";
import { ApiResponse } from "../../core/models/api-response.model";
import { Category } from "../../core/models/shop.model";
import { Icon } from "../../shared/components/icon/icon";
import { AuthService } from "../../core/auth/auth.service";
import { RoleService } from "../../core/auth/role.service";
import { AuthModalService } from "../../core/auth/auth-modal.service";
import { CartService } from "../../core/services/cart.service";
import { ThemeService } from "../../core/services/theme.service";
import { SearchBar } from "../../shared/components/search-bar/search-bar";
import { AccountMenu } from "../../shared/components/account-menu/account-menu";
import { CartBadge } from "../../shared/components/cart-badge/cart-badge";
import { NotificationBell } from "../../shared/components/notification-bell/notification-bell";

const UTILITIES_PREFIXES = ["/tools", "/money", "/work", "/docs", "/code"];

@Component({
  selector: "app-header",
  standalone: true,
  imports: [RouterLink, SearchBar, AccountMenu, CartBadge, NotificationBell, Icon],
  templateUrl: "./header.html",
  styleUrl: "./header.scss",
})
export class Header {
  protected readonly authService = inject(AuthService);
  protected readonly theme = inject(ThemeService);
  protected readonly roles = inject(RoleService);
  private readonly authModalService = inject(AuthModalService);
  private readonly cartService = inject(CartService);
  private readonly router = inject(Router);
  private readonly api = inject(ApiService);
  protected readonly categories = signal<Category[]>([]);

  private readonly currentUrl = signal<string>(this.router.url);

  // A product search box has no business sitting above a calculator or
  // a to-do list - hidden whenever the active route is a Utilities
  // section, present everywhere else (Home, Shop, Travel).
  protected readonly showSearch = computed<boolean>(
    () =>
      !UTILITIES_PREFIXES.some((prefix) =>
        this.currentUrl().startsWith(prefix),
      ),
  );

  constructor() {
    this.api.get<ApiResponse<Category[]>>("/categories").subscribe({
      next: (res) => this.categories.set(res.data),
      error: () => {},
    });
    this.router.events
      .pipe(
        filter(
          (event): event is NavigationEnd => event instanceof NavigationEnd,
        ),
      )
      .subscribe(() => {
        this.currentUrl.set(this.router.url);
      });

    // Loaded here, globally, so the cart badge is correct even before the
    // user ever visits /shop. Re-runs on login and logout (loadCart empties
    // the cart when logged out).
    effect(() => {
      this.authService.isAuthenticated();
      untracked(() => {
        if (!this.roles.isPortalUser()) this.cartService.loadCart();
        else this.cartService.clear();
      });
    });
  }

  protected openSignIn(): void {
    this.authModalService.open("login");
  }
}
