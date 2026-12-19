import { Component, computed, input } from '@angular/core';

/** Read-only star rating: 5 glyphs partly filled to the average, plus the review count. */
@Component({
  selector: 'app-stars',
  standalone: true,
  template: `
    <span class="stars" role="img" [attr.aria-label]="label()">
      <span class="stars__glyphs" aria-hidden="true">
        ★★★★★
        <span class="stars__fill" [style.width.%]="percent()">★★★★★</span>
      </span>
      @if (count() !== null) {
      <span aria-hidden="true">({{ count() }})</span>
      }
    </span>
  `,
})
export class Stars {
  readonly value = input.required<number>();
  readonly count = input<number | null>(null);
  protected readonly percent = computed(() => Math.max(0, Math.min(5, this.value())) * 20);
  protected readonly label = computed(
    () => `Rated ${this.value().toFixed(1)} out of 5` + (this.count() !== null ? ` from ${this.count()} reviews` : ''),
  );
}
