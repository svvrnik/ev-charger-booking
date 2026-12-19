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

  it('wyciąga pole detail z ProblemDetail i rzuca Error z tym tekstem', async () => {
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

  it('wysyła stały X-User-Id (UUID) zapisany w localStorage między wywołaniami', async () => {
    fetchMock.mockImplementation(async () =>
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

  it('dla odpowiedzi błędu bez JSON-a rzuca "Błąd serwera (500)"', async () => {
    fetchMock.mockResolvedValueOnce(
      new Response('Internal Server Error', {
        status: 500,
        headers: { 'Content-Type': 'text/plain' },
      }),
    );

    await expect(fetchUserReservations()).rejects.toThrow('Błąd serwera (500)');
  });

  it('odpowiedź 204 (anulowanie) nie wywala parsowania JSON', async () => {
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }));

    await expect(cancelReservation(42)).resolves.toBeUndefined();
    const firstId = getHeader(fetchMock.mock.calls[0][1], 'X-User-Id');
    expect(firstId).toBeTruthy();
  });
});