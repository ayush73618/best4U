import { describe, expect, it } from 'vitest';
import { ApiError } from './api-error';

describe('ApiError', () => {
  it('keeps the message and HTTP status', () => {
    const err = new ApiError('Nope', 403);
    expect(err).toBeInstanceOf(Error);
    expect(err.message).toBe('Nope');
    expect(err.status).toBe(403);
  });
});
