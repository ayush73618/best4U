import { Component } from '@angular/core';
import { EmptyState } from '../../shared/components/empty-state/empty-state';

@Component({
  selector: 'app-not-found',
  standalone: true,
  imports: [EmptyState],
  template: `<app-empty-state
    icon="🧭"
    title="Page not found"
    message="The page you're looking for doesn't exist or has moved."
    actionLabel="Back to home"
    actionRoute="/"
    [actionPrimary]="true"
  />`,
})
export class NotFound {}
