// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  adminLogin,
  adminLogout,
  ApiError,
  cancelBooking,
  createBooking,
  fetchAdminServices,
  getAdminMe,
  isApiError,
  mapApiErrorMessage,
  subscribeUnauthorized,
} from './api';

function makeResponse(
  status: number,
  body?: string,
  headers: Record<string, string> = {}
): Response {
  const init: ResponseInit = {
    status,
    headers,
  };
  if (status === 204 || status === 205) {
    return new Response(null, init);
  }
  return new Response(body ?? '', init);
}

describe('api service layer', () => {
  const fetchMock = vi.fn<typeof fetch>();

  beforeEach(() => {
    fetchMock.mockReset();
    vi.stubGlobal('fetch', fetchMock);
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  describe('ApiError mapping and ProblemDetail parsing', () => {
    it('maps ProblemDetail code and status into ApiError for 409 conflicts', async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse(
          409,
          JSON.stringify({
            type: 'about:blank',
            title: 'Conflit métier',
            status: 409,
            detail: 'Raw backend detail',
            code: 'SLOT_ALREADY_BOOKED',
          }),
          { 'content-type': 'application/problem+json' }
        )
      );

      let caught: unknown;
      try {
        await createBooking({
          slotId: 42,
          name: 'Amine Alami',
          email: 'amine@example.com',
        });
      } catch (err) {
        caught = err;
      }

      expect(isApiError(caught)).toBe(true);
      const apiError = caught as ApiError;
      expect(apiError.status).toBe(409);
      expect(apiError.code).toBe('SLOT_ALREADY_BOOKED');
      expect(apiError.errors).toEqual([]);
      expect(apiError.userMessage).toBe(
        mapApiErrorMessage(409, 'SLOT_ALREADY_BOOKED')
      );
      expect(apiError.userMessage).not.toContain('Raw backend detail');
    });

    it('preserves field validation errors[] for 400 VALIDATION_ERROR', async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse(
          400,
          JSON.stringify({
            status: 400,
            code: 'VALIDATION_ERROR',
            errors: [
              { field: 'email', message: 'Adresse email invalide' },
              { field: 'name', message: 'Le nom est obligatoire' },
            ],
          }),
          { 'content-type': 'application/json' }
        )
      );

      let caught: unknown;
      try {
        await createBooking({ slotId: 1, name: '', email: 'bad' });
      } catch (err) {
        caught = err;
      }

      expect(isApiError(caught)).toBe(true);
      const apiError = caught as ApiError;
      expect(apiError.status).toBe(400);
      expect(apiError.code).toBe('VALIDATION_ERROR');
      expect(apiError.errors).toEqual([
        { field: 'email', message: 'Adresse email invalide' },
        { field: 'name', message: 'Le nom est obligatoire' },
      ]);
      expect(apiError.userMessage).toBe(
        mapApiErrorMessage(400, 'VALIDATION_ERROR')
      );
    });

    it('maps documented error codes and HTTP status fallbacks to French messages', () => {
      expect(mapApiErrorMessage(404, 'SLOT_NOT_FOUND')).toBe(
        'Ce créneau n’est plus disponible.'
      );
      expect(mapApiErrorMessage(409, 'BOOKING_ALREADY_CANCELLED')).toContain(
        'annulé'
      );
      expect(mapApiErrorMessage(409, 'CANCELLATION_DEADLINE_PASSED')).toContain(
        'délai'
      );
      expect(mapApiErrorMessage(409, 'SLOT_OVERLAP')).toContain('chevauche');
      expect(mapApiErrorMessage(429, 'RATE_LIMIT_EXCEEDED')).toContain(
        'patienter'
      );
      expect(mapApiErrorMessage(401)).toContain('Authentification');
      expect(mapApiErrorMessage(403)).toContain('non autorisée');
      expect(mapApiErrorMessage(503)).toContain('serveur');
      expect(mapApiErrorMessage(0)).toContain('inaccessible');
    });

    it('sends name (not fullName) and relative /api URL on createBooking', async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse(
          201,
          JSON.stringify({
            bookingId: 10,
            confirmationCode: 'CODE-123',
            status: 'CONFIRMED',
            serviceName: 'Consultation',
            date: '2026-12-10',
            startTime: '09:00',
            endTime: '09:30',
          }),
          { 'content-type': 'application/json' }
        )
      );

      const result = await createBooking({
        slotId: 7,
        name: 'Salma Bennani',
        email: 'salma@example.com',
      });

      expect(result.confirmationCode).toBe('CODE-123');
      expect(fetchMock).toHaveBeenCalledTimes(1);
      const [url, init] = fetchMock.mock.calls[0];
      expect(url).toBe('/api/bookings');
      expect(init?.credentials).toBe('same-origin');
      expect(JSON.parse(String(init?.body))).toEqual({
        slotId: 7,
        name: 'Salma Bennani',
        email: 'salma@example.com',
      });
    });

    it('attaches X-XSRF-TOKEN header on mutating admin calls', async () => {
      document.cookie = 'XSRF-TOKEN=csrf-secret-token; path=/';
      fetchMock.mockResolvedValueOnce(
        makeResponse(200, JSON.stringify({ username: 'admin' }), {
          'content-type': 'application/json',
        })
      );

      await adminLogin({ username: 'admin', password: 'secret' });

      const [url, init] = fetchMock.mock.calls[0];
      expect(url).toBe('/api/admin/login');
      const headers = new Headers(init?.headers);
      expect(headers.get('X-XSRF-TOKEN')).toBe('csrf-secret-token');
    });
  });

  describe('204 No Content handling', () => {
    it('resolves void cleanly on 204 response for cancelBooking', async () => {
      fetchMock.mockResolvedValueOnce(makeResponse(204));

      await expect(
        cancelBooking({ confirmationCode: 'RDV-TEST-CODE' })
      ).resolves.toBeUndefined();

      const [url, init] = fetchMock.mock.calls[0];
      expect(url).toBe('/api/bookings/cancel');
      expect(init?.method).toBe('POST');
    });

    it('resolves void cleanly on 204 response for adminLogout', async () => {
      document.cookie = 'XSRF-TOKEN=tok-123; path=/';
      fetchMock.mockResolvedValueOnce(makeResponse(204));

      await expect(adminLogout()).resolves.toBeUndefined();

      const [url, init] = fetchMock.mock.calls[0];
      expect(url).toBe('/api/admin/logout');
      const headers = new Headers(init?.headers);
      expect(headers.get('X-XSRF-TOKEN')).toBe('tok-123');
    });
  });

  describe('non-JSON error body handling', () => {
    it('maps HTML 429 response from Nginx to ApiError without SyntaxError', async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse(429, '<html><body>429 Too Many Requests</body></html>', {
          'content-type': 'text/html',
        })
      );

      let caught: unknown;
      try {
        await cancelBooking({ confirmationCode: 'RDV-TEST-CODE' });
      } catch (err) {
        caught = err;
      }

      expect(isApiError(caught)).toBe(true);
      const apiError = caught as ApiError;
      expect(apiError.status).toBe(429);
      expect(apiError.code).toBe('UNKNOWN_ERROR');
      expect(apiError.errors).toEqual([]);
      expect(apiError.userMessage).toBe(mapApiErrorMessage(429));
    });

    it('handles malformed JSON error body gracefully on 502', async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse(502, '{not valid json', {
          'content-type': 'application/json',
        })
      );

      let caught: unknown;
      try {
        await createBooking({
          slotId: 1,
          name: 'Test User',
          email: 'test@example.com',
        });
      } catch (err) {
        caught = err;
      }

      expect(isApiError(caught)).toBe(true);
      const apiError = caught as ApiError;
      expect(apiError.status).toBe(502);
      expect(apiError.code).toBe('UNKNOWN_ERROR');
      expect(apiError.userMessage).toBe(mapApiErrorMessage(502));
    });
  });

  describe('network error handling', () => {
    it('throws ApiError with status 0 and NETWORK_ERROR when fetch rejects', async () => {
      fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'));

      let caught: unknown;
      try {
        await createBooking({
          slotId: 1,
          name: 'Test User',
          email: 'test@example.com',
        });
      } catch (err) {
        caught = err;
      }

      expect(isApiError(caught)).toBe(true);
      const apiError = caught as ApiError;
      expect(apiError.status).toBe(0);
      expect(apiError.code).toBe('NETWORK_ERROR');
      expect(apiError.errors).toEqual([]);
      expect(apiError.userMessage).toBe(mapApiErrorMessage(0));
    });
  });

  describe('unauthorized listener', () => {
    it('notifies subscribers on 401 from protected admin endpoints but not /admin/me or /admin/login', async () => {
      const listener = vi.fn();
      const unsubscribe = subscribeUnauthorized(listener);

      fetchMock
        .mockResolvedValueOnce(makeResponse(401, JSON.stringify({ status: 401 }), { 'content-type': 'application/json' }))
        .mockResolvedValueOnce(makeResponse(401, JSON.stringify({ status: 401 }), { 'content-type': 'application/json' }))
        .mockResolvedValueOnce(makeResponse(401, JSON.stringify({ status: 401 }), { 'content-type': 'application/json' }));

      await expect(getAdminMe()).rejects.toBeInstanceOf(ApiError);
      expect(listener).not.toHaveBeenCalled();

      await expect(
        adminLogin({ username: 'admin', password: 'wrong' })
      ).rejects.toBeInstanceOf(ApiError);
      expect(listener).not.toHaveBeenCalled();

      await expect(fetchAdminServices()).rejects.toBeInstanceOf(ApiError);
      expect(listener).toHaveBeenCalledTimes(1);

      unsubscribe();
    });
  });
});
