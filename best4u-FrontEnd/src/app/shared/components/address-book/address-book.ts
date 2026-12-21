import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { ApiService } from '../../../core/services/api.service';
import { ToastService } from '../../../core/services/toast.service';
import { ApiResponse } from '../../../core/models/api-response.model';
import { Address, AddressInput } from '../../../core/models/shop.model';

const EMPTY: AddressInput = { fullName: '', phone: '', line1: '', line2: '', city: '', state: '', pincode: '' };

/**
 * The user's saved delivery addresses: list, add, edit, delete, set default.
 * With `selectable`, each address can be picked (checkout); `selected` emits the chosen id (or null).
 */
@Component({
  selector: 'app-address-book',
  standalone: true,
  templateUrl: './address-book.html',
  styleUrl: './address-book.scss',
})
export class AddressBook implements OnInit {
  private readonly http = inject(ApiService);
  private readonly toast = inject(ToastService);

  readonly selectable = input(false);
  readonly selected = output<number | null>();

  protected readonly addresses = signal<Address[]>([]);
  protected readonly loading = signal(true);
  protected readonly chosenId = signal<number | null>(null);
  protected readonly formOpen = signal(false);
  protected readonly editingId = signal<number | null>(null);
  protected readonly form = signal<AddressInput>({ ...EMPTY });
  protected readonly errors = signal<Partial<Record<keyof AddressInput, string>>>({});
  protected readonly saving = signal(false);

  ngOnInit(): void {
    this.load();
  }

  private load(preferId?: number): void {
    this.http.get<ApiResponse<Address[]>>('/addresses').subscribe({
      next: (res) => {
        this.addresses.set(res.data);
        this.loading.set(false);
        const keep = preferId ?? this.chosenId();
        const pick = res.data.find((a) => a.id === keep) ?? res.data.find((a) => a.isDefault) ?? res.data[0];
        this.choose(pick?.id ?? null);
        if (res.data.length === 0) this.openAdd();
      },
      error: () => {
        this.loading.set(false);
        this.toast.error('Could not load your addresses.');
      },
    });
  }

  protected choose(id: number | null): void {
    this.chosenId.set(id);
    this.selected.emit(id);
  }

  protected openAdd(): void {
    this.editingId.set(null);
    this.form.set({ ...EMPTY });
    this.errors.set({});
    this.formOpen.set(true);
  }

  protected openEdit(a: Address): void {
    this.editingId.set(a.id);
    this.form.set({ fullName: a.fullName, phone: a.phone, line1: a.line1, line2: a.line2 ?? '', city: a.city, state: a.state, pincode: a.pincode });
    this.errors.set({});
    this.formOpen.set(true);
  }

  protected cancel(): void {
    this.formOpen.set(false);
  }

  protected set(field: keyof AddressInput, value: string): void {
    this.form.update((f) => ({ ...f, [field]: value }));
  }

  /** Mirrors the server rules so mistakes show up before the request. */
  private validate(): boolean {
    const f = this.form();
    const e: Partial<Record<keyof AddressInput, string>> = {};
    if (!f.fullName.trim()) e.fullName = 'Enter the name of the person receiving the order.';
    const digits = f.phone.replace(/[\s-]/g, '').replace(/^(\+91|0)/, '');
    if (!/^[6-9][0-9]{9}$/.test(digits)) e.phone = 'Enter a 10-digit Indian mobile number.';
    if (!f.line1.trim()) e.line1 = 'Enter the house number and street.';
    if (!f.city.trim()) e.city = 'Enter the city.';
    if (!f.state.trim()) e.state = 'Enter the state.';
    if (!/^[1-9][0-9]{5}$/.test(f.pincode.trim())) e.pincode = 'Enter a 6-digit PIN code.';
    this.errors.set(e);
    return Object.keys(e).length === 0;
  }

  protected save(): void {
    if (this.saving() || !this.validate()) return;
    this.saving.set(true);
    const f = this.form();
    const body = { ...f, line2: f.line2?.trim() || null };
    const id = this.editingId();
    const req = id === null
      ? this.http.post<ApiResponse<Address>>('/addresses', body)
      : this.http.put<ApiResponse<Address>>(`/addresses/${id}`, body);
    req.subscribe({
      next: (res) => {
        this.saving.set(false);
        this.formOpen.set(false);
        this.toast.success(id === null ? 'Address saved.' : 'Address updated.');
        this.load(res.data.id);
      },
      error: (err: Error) => {
        this.saving.set(false);
        this.toast.error(err.message);
      },
    });
  }

  protected makeDefault(a: Address): void {
    this.http.put(`/addresses/${a.id}/default`, {}).subscribe({
      next: () => this.load(),
      error: (err: Error) => this.toast.error(err.message),
    });
  }

  protected remove(a: Address): void {
    if (!confirm('Delete this address?')) return;
    this.http.delete(`/addresses/${a.id}`).subscribe({
      next: () => {
        this.toast.success('Address deleted.');
        this.load();
      },
      error: (err: Error) => this.toast.error(err.message),
    });
  }
}
