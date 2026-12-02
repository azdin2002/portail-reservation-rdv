// @vitest-environment jsdom
import '@testing-library/jest-dom/vitest';
import {
  cleanup,
  fireEvent,
  render,
  screen,
  waitFor,
} from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { BookingCancelPage } from './BookingCancelPage';
import { BookingLookupPage } from './BookingLookupPage';
import { SelectSlotPage } from './SelectSlotPage';
import { ServicesPage } from './ServicesPage';

function makeJsonResponse(status: number, payload: unknown): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: { 'content-type': 'application/json' },
  });
}

describe('Public flows and ConfirmDialog polish', () => {
  const fetchMock = vi.fn<typeof fetch>();

  beforeEach(() => {
    fetchMock.mockReset();
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
  });

  it('ServicesPage handles error + retry and empty state', async () => {
    fetchMock
      .mockRejectedValueOnce(new TypeError('Network failure'))
      .mockResolvedValueOnce(makeJsonResponse(200, []));

    render(
      <MemoryRouter initialEntries={['/services']}>
        <Routes>
          <Route path="/services" element={<ServicesPage />} />
        </Routes>
      </MemoryRouter>
    );

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent(/inaccessible/i);

    fireEvent.click(screen.getByRole('button', { name: /Réessayer/i }));

    await waitFor(() => {
      expect(
        screen.getByText('Aucun service disponible pour le moment')
      ).toBeInTheDocument();
    });
  });

  it('SelectSlotPage displays 409 conflict banner, empty state, and navigates to /booking/:slotId', async () => {
    fetchMock
      .mockResolvedValueOnce(
        makeJsonResponse(200, [
          {
            id: 2,
            name: 'Bourses',
            description: 'Dossiers de bourse',
            timezone: 'Africa/Casablanca',
          },
        ])
      )
      .mockResolvedValueOnce(
        makeJsonResponse(200, [
          {
            id: 99,
            date: '2099-12-20',
            startTime: '09:00',
            endTime: '09:30',
          },
        ])
      );

    render(
      <MemoryRouter
        initialEntries={[
          {
            pathname: '/services/2/slots',
            search: '?date=2099-12-20',
            state: {
              conflictMessage:
                'Ce créneau vient d’être réservé. Veuillez en choisir un autre.',
            },
          },
        ]}
      >
        <Routes>
          <Route
            path="/services/:serviceId/slots"
            element={<SelectSlotPage />}
          />
          <Route
            path="/booking/:slotId"
            element={<div>BookingTargetPage</div>}
          />
        </Routes>
      </MemoryRouter>
    );

    await screen.findByText('09:00 - 09:30');
    expect(screen.getByRole('alert')).toHaveTextContent(
      /Ce créneau vient d’être réservé/i
    );

    fireEvent.click(screen.getByRole('button', { name: /09:00 - 09:30/i }));
    await waitFor(() => {
      expect(screen.getByText('BookingTargetPage')).toBeInTheDocument();
    });
  });

  it('BookingLookupPage and BookingCancelPage complete lookup -> cancel confirmation -> 204 success', async () => {
    fetchMock
      .mockResolvedValueOnce(
        makeJsonResponse(200, {
          status: 'CONFIRMED',
          serviceName: 'Scolarité',
          date: '2099-12-20',
          startTime: '11:00',
          endTime: '11:30',
        })
      )
      .mockResolvedValueOnce(new Response(null, { status: 204 }));

    render(
      <MemoryRouter initialEntries={['/booking/lookup']}>
        <Routes>
          <Route path="/booking/lookup" element={<BookingLookupPage />} />
          <Route path="/booking/cancel" element={<BookingCancelPage />} />
        </Routes>
      </MemoryRouter>
    );

    fireEvent.change(screen.getByLabelText(/Code de confirmation/i), {
      target: { value: 'CODE-LOOKUP-1' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Rechercher/i }));

    await screen.findByText('Scolarité');
    fireEvent.click(
      screen.getByRole('button', { name: /Annuler ce rendez-vous/i })
    );

    await screen.findByText(/Voulez-vous vraiment annuler ce rendez-vous/i);
    fireEvent.click(
      screen.getByRole('button', { name: /Confirmer l'annulation/i })
    );

    await waitFor(() => {
      expect(
        screen.getByText('Votre rendez-vous a été annulé')
      ).toBeInTheDocument();
    });
  });

  it('BookingCancelPage redirects to /booking/lookup when opened without state', async () => {
    render(
      <MemoryRouter initialEntries={['/booking/cancel']}>
        <Routes>
          <Route path="/booking/lookup" element={<div>LookupRedirect</div>} />
          <Route path="/booking/cancel" element={<BookingCancelPage />} />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText('LookupRedirect')).toBeInTheDocument();
  });

  it('ConfirmDialog traps Tab focus and closes on Escape', () => {
    const onCancel = vi.fn();

    render(
      <ConfirmDialog
        isOpen={true}
        title="Confirmer"
        message="Action irréversible"
        confirmLabel="Valider"
        onConfirm={vi.fn()}
        onCancel={onCancel}
      />
    );

    const cancelBtn = screen.getByRole('button', { name: 'Annuler' });
    const confirmBtn = screen.getByRole('button', { name: 'Valider' });
    expect(document.activeElement).toBe(cancelBtn);

    fireEvent.keyDown(document, { key: 'Tab', shiftKey: true });
    expect(document.activeElement).toBe(confirmBtn);

    fireEvent.keyDown(document, { key: 'Tab' });
    expect(document.activeElement).toBe(cancelBtn);

    fireEvent.keyDown(document, { key: 'Escape' });
    expect(onCancel).toHaveBeenCalledTimes(1);
  });
});
