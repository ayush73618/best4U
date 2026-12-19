import { Injectable, inject, signal } from "@angular/core";
import { ApiService } from "./api.service";
import { ApiResponse } from "../models/api-response.model";
import { Notification } from "../models/notification.model";
import { Page } from "../models/shop.model";
import { AuthService } from "../auth/auth.service";

@Injectable({ providedIn: "root" })
export class NotificationService {
  private readonly http = inject(ApiService);
  private readonly authService = inject(AuthService);
  private readonly baseUrl = `/notifications`;

  readonly unreadCount = signal(0);
  readonly loadFailed = signal(false);
  readonly notifications = signal<Notification[]>([]);

  loadUnreadCount(): void {
    if (!this.authService.isAuthenticated()) {
      this.unreadCount.set(0);
      return;
    }
    this.http
      .get<ApiResponse<number>>(`${this.baseUrl}/unread-count`)
      .subscribe({
        next: (res) => this.unreadCount.set(res.data),
        error: () => {},
      });
  }

  loadNotifications(): void {
    if (!this.authService.isAuthenticated()) return;
    this.loadFailed.set(false);
    this.http
      .get<ApiResponse<Page<Notification>>>(`${this.baseUrl}?size=20`)
      .subscribe({
        next: (res) => this.notifications.set(res.data.content),
        error: () => this.loadFailed.set(true),
      });
  }

  markAllRead(): void {
    this.http
      .post<ApiResponse<void>>(`${this.baseUrl}/mark-read`, {})
      .subscribe({
        next: () => {
          this.unreadCount.set(0);
          this.notifications.update((list) =>
            list.map((n) => ({ ...n, isRead: true })),
          );
        },
        error: () => {},
      });
  }
}
