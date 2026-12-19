import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

type Options = { withCredentials?: boolean };

/**
 * The one place that knows where the backend lives. Features pass paths
 * relative to the API root, e.g. api.get('/products').
 */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  url(path: string): string {
    return `${environment.apiBaseUrl}${path}`;
  }

  get<T>(path: string, options: Options = {}): Observable<T> {
    return this.http.get<T>(this.url(path), options);
  }

  post<T>(path: string, body: unknown, options: Options = {}): Observable<T> {
    return this.http.post<T>(this.url(path), body, options);
  }

  put<T>(path: string, body: unknown, options: Options = {}): Observable<T> {
    return this.http.put<T>(this.url(path), body, options);
  }

  patch<T>(path: string, body: unknown, options: Options = {}): Observable<T> {
    return this.http.patch<T>(this.url(path), body, options);
  }

  delete<T>(path: string, options: Options = {}): Observable<T> {
    return this.http.delete<T>(this.url(path), options);
  }
}
