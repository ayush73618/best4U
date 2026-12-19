import { Pipe, PipeTransform } from '@angular/core';

/** Rupee amounts: whole numbers without decimals, otherwise exactly two (₹1,599 / ₹1,599.20). */
@Pipe({ name: 'inr', standalone: true })
export class InrPipe implements PipeTransform {
  private readonly whole = new Intl.NumberFormat('en-IN', { maximumFractionDigits: 0 });
  private readonly cents = new Intl.NumberFormat('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

  transform(value: number | null | undefined): string {
    if (value === null || value === undefined || Number.isNaN(value)) return '';
    return '₹' + (Math.abs(value - Math.round(value)) < 0.005 ? this.whole.format(Math.round(value)) : this.cents.format(value));
  }
}
