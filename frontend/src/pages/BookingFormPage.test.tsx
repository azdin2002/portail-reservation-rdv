// @vitest-environment jsdom
import '@testing-library/jest-dom/vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { BookingFormPage } from './BookingFormPage';

function makeJsonResponse(status: number, payload: unknown): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: { 'content-type': 'application/json' },
  });
}

const SlotsSpy: React.FC = () => {
  const location = useLocation();
  const state = location.state as { conflictMessage?: string } | null;
  return (
    <div>
      <span>SlotsPage:{location.pathname}{location.search}</span>
      {state?.conflictMessage && (
        <span role="alert">{state.conflictMessage}</span>
      )}
    </div>
  );
};

describe('BookingFormPage', () => {
  const fetchMock = vi.fn<typeof fetch>();

  beforeEach(() => {
    fetchMock.mockReset();
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
  });

  it('loads GET /api/slots/{id} and shows unavailable message on 404', async () => {
    fetchMock.mockResolvedValueOnce(
      makeJsonResponse(404, {
        status: 404,
        code: 'SLOT_NOT_FOUND',
      })
    );

    render(
      <MemoryRouter initialEntries={['/booking/99']}>
        <Routes>
          <Route
            path="/booking/:slotId"
            element={<BookingFormPage onBookingSuccess={vi.fn()} />}
          />
        </Routes>
      </MemoryRouter>
    );

    await waitFor(() => {
      expect(
        screen.getByText("Ce créneau n'est plus disponible")
      ).toBeInTheDocument();
    });
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/slots/99',
      expect.objectContaining({ method: 'GET' })
    );
  });

  it('displays per-field validation errors with role="alert"', async () => {
    fetchMock.mockResolvedValueOnce(
      makeJsonResponse(200, {
        id: 42,
        serviceId: 3,
        serviceName: 'Service Scolarité',
        timezone: 'Africa/Casablanca',
        date: '2026-12-10',
        startTime: '09:00',
        endTime: '09:30',
      })
    );

    render(
      <MemoryRouter initialEntries={['/booking/42']}>
        <Routes>
          <Route
            path="/booking/:slotId"
            element={<BookingFormPage onBookingSuccess={vi.fn()} />}
          />
        </Routes>
      </MemoryRouter>
    );

    await screen.findByText('Service Scolarité');

    fireEvent.change(screen.getByLabelText(/Nom complet/i), {
      target: { value: '   ' },
    });
    fireEvent.change(screen.getByLabelText(/Adresse email/i), {
      target: { value: 'not-an-email' },
    });
    fireEvent.click(
      screen.getByRole('button', { name: /Confirmer la réservation/i })
    );

    const alerts = await screen.findAllByRole('alert');
    expect(alerts.map((a) => a.textContent)).toEqual(
      expect.arrayContaining([
        'Veuillez saisir votre nom complet.',
        'Veuillez saisir une adresse email valide.',
      ])
    );
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('redirects back to service slots for the same date on 409 conflict', async () => {
    fetchMock
      .mockResolvedValueOnce(
        makeJsonResponse(200, {
          id: 42,
          serviceId: 3,
          serviceName: 'Service Scolarité',
          timezone: 'Africa/Casablanca',
          date: '2026-12-10',
          startTime: '09:00',
          endTime: '09:30',
        })
      )
      .mockResolvedValueOnce(
        makeJsonResponse(409, {
          status: 409,
          code: 'SLOT_ALREADY_BOOKED',
        })
      );

    render(
      <MemoryRouter initialEntries={['/booking/42']}>
        <Routes>
          <Route
            path="/booking/:slotId"
            element={<BookingFormPage onBookingSuccess={vi.fn()} />}
          />
          <Route path="/services/:serviceId/slots" element={<SlotsSpy />} />
        </Routes>
      </MemoryRouter>
    );

    await screen.findByText('Service Scolarité');

    fireEvent.change(screen.getByLabelText(/Nom complet/i), {
      target: { value: 'Nadia Idrissi' },
    });
    fireEvent.change(screen.getByLabelText(/Adresse email/i), {
      target: { value: 'nadia@example.com' },
    });
    fireEvent.click(
      screen.getByRole('button', { name: /Confirmer la réservation/i })
    );

    await waitFor(() => {
      expect(
        screen.getByText('SlotsPage:/services/3/slots?date=2026-12-10')
      ).toBeInTheDocument();
    });
    expect(screen.getByRole('alert')).toHaveTextContent(
      /vient d’être réservé/i
    );
  });
});
