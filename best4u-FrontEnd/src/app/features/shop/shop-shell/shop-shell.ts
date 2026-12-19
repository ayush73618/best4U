import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';

// Neutral page frame for every /shop screen; navigation lives in the site header.
@Component({
  selector: 'app-shop-shell',
  standalone: true,
  imports: [RouterOutlet],
  template: `<main class="shop-page b4u-container"><router-outlet /></main>`,
  styles: [`.shop-page { padding-top: 24px; padding-bottom: 56px; min-height: 60vh; }`],
})
export class ShopShell {}
