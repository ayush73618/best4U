// Reads the expiry time (in ms since epoch) from a JWT's `exp` claim. Only
// used to decide when to log out - the backend still verifies every token.
// A missing or malformed token returns 0, so it counts as expired.
export function tokenExpiresAt(token: string | null): number {
  const payload = token?.split(".")[1];
  if (!payload) return 0;
  try {
    const json = atob(payload.replace(/-/g, "+").replace(/_/g, "/"));
    const exp: unknown = JSON.parse(json).exp;
    return typeof exp === "number" ? exp * 1000 : 0;
  } catch {
    return 0;
  }
}

export function isTokenExpired(token: string | null): boolean {
  return tokenExpiresAt(token) <= Date.now();
}
