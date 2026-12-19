import { Component, computed, inject, input, output } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Product } from '../../../core/models/shop.model';
import { ImageService } from '../../../core/services/image.service';
import { RoleService } from '../../../core/auth/role.service';
import { FadeImage, Reveal } from '../../directives/reveal.directive';
import { InrPipe } from '../../pipes/inr.pipe';
import { Stars } from '../stars/stars';

/** The one product card used by the home rails, the shop grid and similar lists. */
@Component({
  selector: 'app-product-card',
  standalone: true,
  imports: [DecimalPipe, InrPipe, RouterLink, Stars, Reveal, FadeImage],
  templateUrl: './product-card.html',
  styleUrl: './product-card.scss',
})
export class ProductCard {
  private readonly images = inject(ImageService);
  protected readonly roles = inject(RoleService);

  readonly product = input.required<Product>();
  readonly index = input(0);
  /** Show the quick "Add to cart" button (hidden for portal accounts and when unavailable). */
  readonly quickAdd = input(true);
  readonly add = output<Product>();

  protected readonly image = computed(() =>
    this.images.resolveFirst(this.product().imageUrls, '/placeholder-product.svg'),
  );
  protected readonly canQuickAdd = computed(
    () => this.quickAdd() && !this.roles.isPortalUser() && this.product().inStock && this.product().variants.length === 0,
  );
}
