import { cancelReservation, fetchUserReservations } from './api';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

function getHeader(init: RequestInit | undefined, name: string): string | null {
  const headers = init?.headers;
  if (!headers) return null;
  if (headers instanceof Headers) return headers.get(name);
  if (Array.isArray(headers)) {
    const pair = headers.find(([k]) => k.toLowerCase() === name.toLowerCase());
    return pair ? pair[1] : null;
  }
  const key = Object.keys(headers).find((k) => k.toLowerCase() === name.toLowerCase());
  return key ? headers[key] : null;
}

describe('api client', () => {
  const fetchMock = vi.fn<typeof fetch>();

  beforeEach(() => {
    localStorage.clear();
    fetchMock.mockReset();
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('extracts detail from ProblemDetail and throws Error with that message', async () => {
    fetchMock.mockResolvedValueOnce(
      new Response(
        JSON.stringify({
          title: 'Conflict',
          status: 409,
          detail: 'This charger is already reserved in the selected time slot',
        }),
        {
          status: 409,
          headers: { 'Content-Type': 'application/problem+json' },
        },
      ),
    );

    await expect(fetchUserReservations()).rejects.toThrow(
      'This charger is already reserved in the selected time slot',
    );
  });

  it('sends a persistent X-User-Id UUID stored in localStorage across requests', async () => {  fetchMock.mockImplementation(async () =>
      new Response(JSON.stringify([]), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    );

    await fetchUserReservations();
    await fetchUserReservations();

    expect(fetchMock).toHaveBeenCalledTimes(2);
    const firstId = getHeader(fetchMock.mock.calls[0][1], 'X-User-Id');
    const secondId = getHeader(fetchMock.mock.calls[1][1], 'X-User-Id');

    expect(firstId).toMatch(
      /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i,
    );
    expect(secondId).toBe(firstId);
    expect(Object.values(localStorage)).toContain(firstId);
  });

  it('throws "Błąd serwera (500)" for non-JSON error responses', async () => {
    fetchMock.mockResolvedValueOnce(
      new Response('Internal Server Error', {
        status: 500,
        headers: { 'Content-Type': 'text/plain' },
      }),
    );

    await expect(fetchUserReservations()).rejects.toThrow('Błąd serwera (500)');
  });

  it('handles 204 No Content response without failing JSON parsing', async () => {
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }));

    await expect(cancelReservation(42)).resolves.toBeUndefined();
    const firstId = getHeader(fetchMock.mock.calls[0][1], 'X-User-Id');
    expect(firstId).toBeTruthy();
  });
});