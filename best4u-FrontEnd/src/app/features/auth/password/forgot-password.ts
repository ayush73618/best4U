import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';

@Component({
  selector: 'app-forgot-password',
  standalone: true,
  imports: [RouterLink],
  styleUrl: './password-pages.scss',
  template: `
    <form class="pw-card" (submit)="submit($event)">
      <h1>Forgot your password?</h1>
      <p>Enter your account email and we'll send you a reset link.</p>
      <label>
        Email
        <input type="email" required autocomplete="email" [value]="email()" (input)="email.set($any($event.target).value)" />
      </label>
      @if (message()) { <p class="msg msg--ok" role="status">{{ message() }}</p> }
      @if (error()) { <p class="msg msg--error" role="alert">{{ error() }}</p> }
      <button type="submit" [disabled]="loading() || !email()">{{ loading() ? 'Sending…' : 'Send reset link' }}</button>
      <a routerLink="/">Back to home</a>
    </form>
  `,
})
export class ForgotPassword {
  private readonly auth = inject(AuthService);
  protected readonly email = signal('');
  protected readonly loading = signal(false);
  protected readonly message = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);

  protected submit(event: Event): void {
    event.preventDefault();
    this.loading.set(true);
    this.error.set(null);
    this.auth.forgotPassword(this.email().trim()).subscribe({
      next: (res) => { this.message.set(res.message); this.loading.set(false); },
      error: (err) => { this.error.set(err.message); this.loading.set(false); },
    });
  }
}
