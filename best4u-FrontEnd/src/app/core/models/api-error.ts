/** Error thrown by the HTTP error interceptor; keeps the status so callers can branch on 403/404/etc. */
export class ApiError extends Error {
  constructor(message: string, readonly status: number) {
    super(message);
    this.name = 'ApiError';
  }
}
