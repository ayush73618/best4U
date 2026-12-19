import { Component, input } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Icon } from '../icon/icon';

export interface PortalNavItem {
  label: string;
  path: string;
  icon: string;
}

/** Sidebar layout shared by the seller centre and the admin console. */
@Component({
  selector: 'app-portal-shell',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, RouterOutlet, Icon],
  template: `
    <div class="portal b4u-container">
      <aside class="portal__nav">
        <p class="portal__title">{{ title() }}</p>
        <nav [attr.aria-label]="title()">
          @for (item of items(); track item.path) {
          <a class="portal__link" [routerLink]="item.path" routerLinkActive="portal__link--on">
            <app-icon [name]="item.icon" [size]="18" />
            <span>{{ item.label }}</span>
          </a>
          }
        </nav>
      </aside>
      <section class="portal__content"><router-outlet /></section>
    </div>
  `,
  styleUrl: './portal-shell.scss',
})
export class PortalShell {
  readonly title = input.required<string>();
  readonly items = input.required<PortalNavItem[]>();
}
