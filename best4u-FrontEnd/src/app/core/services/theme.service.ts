import { Injectable, signal } from '@angular/core';

const KEY = 'best4u:theme';

/** Light/dark preference. index.html applies the saved value before first paint. */
@Injectable({ providedIn: 'root' })
export class ThemeService {
  readonly dark = signal(document.documentElement.dataset['theme'] === 'dark');

  toggle(): void {
    const next = !this.dark();
    this.dark.set(next);
    document.documentElement.dataset['theme'] = next ? 'dark' : 'light';
    try {
      localStorage.setItem(KEY, next ? 'dark' : 'light');
    } catch {
      // storage unavailable: the choice just won't survive a reload
    }
  }
}
