import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { AuthModalService } from '../../../core/auth/auth-modal.service';

@Component({
  selector: 'app-reset-password',
  standalone: true,
  imports: [RouterLink],
  styleUrl: './password-pages.scss',
  template: `
    <form class="pw-card" (submit)="submit($event)">
      <h1>Choose a new password</h1>
      @if (!token) {
        <p class="msg msg--error" role="alert">This reset link is missing its token. Request a new one.</p>
        <a routerLink="/auth/forgot-password">Request a new link</a>
      } @else {
        <label>
          New password (8–72 characters)
          <input type="password" required minlength="8" maxlength="72" autocomplete="new-password"
                 [value]="password()" (input)="password.set($any($event.target).value)" />
        </label>
        @if (error()) { <p class="msg msg--error" role="alert">{{ error() }}</p> }
        <button type="submit" [disabled]="loading() || password().length < 8">{{ loading() ? 'Saving…' : 'Update password' }}</button>
      }
    </form>
  `,
})
export class ResetPassword {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly modal = inject(AuthModalService);
  protected readonly token = inject(ActivatedRoute).snapshot.queryParamMap.get('token');
  protected readonly password = signal('');
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  protected submit(event: Event): void {
    event.preventDefault();
    if (!this.token) return;
    this.loading.set(true);
    this.error.set(null);
    this.auth.resetPassword(this.token, this.password()).subscribe({
      next: () => { this.router.navigateByUrl('/'); this.modal.open('login'); },
      error: (err) => { this.error.set(err.message); this.loading.set(false); },
    });
  }
}
