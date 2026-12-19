import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-footer',
  standalone: true,
  imports: [RouterLink],
  styleUrl: './footer.scss',
  template: `
    <footer class="site-footer">
      <div class="site-footer__inner">
        <div>
          <strong class="site-footer__brand">Best4U</strong>
          <p>Shop, sell and everyday tools in one place.</p>
        </div>
        <nav aria-label="Footer">
          <a routerLink="/shop">Shop</a>
          <a routerLink="/sell">Sell on Best4U</a>
          <a routerLink="/tools">Tools</a>
          <a routerLink="/shop/orders">My orders</a>
        </nav>
      </div>
      <p class="site-footer__legal">
        © {{ year }} Best4U. All rights reserved. Demo product photos provided by
        <a href="https://pixabay.com" target="_blank" rel="noopener">Pixabay</a>.
      </p>
    </footer>
  `,
})
export class Footer {
  protected readonly year = new Date().getFullYear();
}
