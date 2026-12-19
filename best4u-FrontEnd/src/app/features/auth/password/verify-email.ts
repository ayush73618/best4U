import { Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApiService } from '../../../core/services/api.service';

@Component({
  selector: 'app-verify-email',
  standalone: true,
  imports: [RouterLink],
  styleUrl: './password-pages.scss',
  template: `
    <div class="pw-card">
      <h1>Confirm your email</h1>
      @switch (state()) {
        @case ('working') { <p class="msg" role="status">Checking your link…</p> }
        @case ('done') { <p class="msg msg--ok" role="status">Your email is confirmed. Thank you!</p> }
        @case ('failed') { <p class="msg msg--error" role="alert">{{ error() }}</p> }
      }
      <a routerLink="/">Back to home</a>
    </div>
  `,
})
export class VerifyEmail implements OnInit {
  private readonly api = inject(ApiService);
  private readonly token = inject(ActivatedRoute).snapshot.queryParamMap.get('token');
  protected readonly state = signal<'working' | 'done' | 'failed'>('working');
  protected readonly error = signal('');

  ngOnInit(): void {
    this.api.post('/auth/verify-email', { token: this.token ?? '' }).subscribe({
      next: () => this.state.set('done'),
      error: (err: Error) => {
        this.error.set(err.message);
        this.state.set('failed');
      },
    });
  }
}
