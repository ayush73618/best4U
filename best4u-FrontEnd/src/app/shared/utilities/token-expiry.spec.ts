import { describe, expect, it } from 'vitest';
import { isTokenExpired, tokenExpiresAt } from './token-expiry';

function tokenWithExp(expSeconds: number): string {
  const body = btoa(JSON.stringify({ exp: expSeconds })).replace(/=+$/, '');
  return `header.${body}.sig`;
}

describe('token-expiry', () => {
  it('reads the exp claim in milliseconds', () => {
    expect(tokenExpiresAt(tokenWithExp(2_000_000_000))).toBe(2_000_000_000_000);
  });

  it('treats missing or malformed tokens as expired', () => {
    expect(isTokenExpired(null)).toBe(true);
    expect(isTokenExpired('not-a-jwt')).toBe(true);
    expect(isTokenExpired('a.%%%.c')).toBe(true);
  });

  it('distinguishes past and future expiry', () => {
    const now = Math.floor(Date.now() / 1000);
    expect(isTokenExpired(tokenWithExp(now - 60))).toBe(true);
    expect(isTokenExpired(tokenWithExp(now + 600))).toBe(false);
  });
});
