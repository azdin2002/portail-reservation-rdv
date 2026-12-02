// @vitest-environment jsdom
import '@testing-library/jest-dom/vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { BookingLookupModal } from './BookingLookupModal';

function makeJsonResponse(status: number, payload: unknown): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: { 'content-type': 'application/json' },
  });
}

describe('BookingLookupModal', () => {
  const fetchMock = vi.fn<typeof fetch>();

  beforeEach(() => {
    fetchMock.mockReset();
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
  });

  it('has accessible dialog role, no demo hint, and closes on Escape', () => {
    const onClose = vi.fn();

    render(<BookingLookupModal isOpen={true} onClose={onClose} />);

    expect(screen.getByRole('dialog')).toHaveAttribute('aria-modal', 'true');
    expect(screen.queryByText(/MED-2026-X9K4M2-8942B/i)).not.toBeInTheDocument();

    fireEvent.keyDown(document, { key: 'Escape' });
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('requires confirmation before cancelling and shows success message on 204', async () => {
    fetchMock
      .mockResolvedValueOnce(
        makeJsonResponse(200, {
          status: 'CONFIRMED',
          serviceName: 'Scolarité',
          date: '2026-12-10',
          startTime: '10:00',
          endTime: '10:30',
        })
      )
      .mockResolvedValueOnce(new Response(null, { status: 204 }));

    render(<BookingLookupModal isOpen={true} onClose={vi.fn()} />);

    fireEvent.change(screen.getByLabelText(/Code de confirmation/i), {
      target: { value: 'CODE-XYZ' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Rechercher/i }));

    await screen.findByText('Scolarité');
    expect(screen.queryByText(/Dossier RDV #/i)).not.toBeInTheDocument();

    // First click only opens confirmation prompt (does NOT call cancel API)
    fireEvent.click(
      screen.getByRole('button', { name: /Annuler ce rendez-vous/i })
    );
    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(
      screen.getByText(/Voulez-vous vraiment annuler ce rendez-vous/i)
    ).toBeInTheDocument();

    // Second click confirms cancellation
    fireEvent.click(
      screen.getByRole('button', { name: /Confirmer l'annulation/i })
    );

    await waitFor(() => {
      expect(
        screen.getByText('Votre rendez-vous a été annulé')
      ).toBeInTheDocument();
    });
    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(fetchMock).toHaveBeenLastCalledWith(
      '/api/bookings/cancel',
      expect.objectContaining({ method: 'POST' })
    );
  });

  it('shows mapped French message in role="alert" on 409 CANCELLATION_DEADLINE_PASSED', async () => {
    fetchMock
      .mockResolvedValueOnce(
        makeJsonResponse(200, {
          status: 'CONFIRMED',
          serviceName: 'Scolarité',
          date: '2026-12-10',
          startTime: '10:00',
          endTime: '10:30',
        })
      )
      .mockResolvedValueOnce(
        makeJsonResponse(409, {
          status: 409,
          code: 'CANCELLATION_DEADLINE_PASSED',
        })
      );

    render(<BookingLookupModal isOpen={true} onClose={vi.fn()} />);

    fireEvent.change(screen.getByLabelText(/Code de confirmation/i), {
      target: { value: 'CODE-XYZ' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Rechercher/i }));

    await screen.findByText('Scolarité');
    fireEvent.click(
      screen.getByRole('button', { name: /Annuler ce rendez-vous/i })
    );
    fireEvent.click(
      screen.getByRole('button', { name: /Confirmer l'annulation/i })
    );

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent(/délai d’annulation.*dépassé/i);
  });
});
