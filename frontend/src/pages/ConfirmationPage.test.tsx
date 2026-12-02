// @vitest-environment jsdom
import '@testing-library/jest-dom/vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { ConfirmationPage } from './ConfirmationPage';

describe('ConfirmationPage', () => {
  afterEach(() => {
    cleanup();
  });

  it('shows unavailable fallback with lookup link when opened without confirmation state', () => {
    render(
      <MemoryRouter initialEntries={['/booking/confirmation']}>
        <Routes>
          <Route
            path="/booking/confirmation"
            element={
              <ConfirmationPage
                confirmedDetails={null}
                onOpenLookupModal={vi.fn()}
              />
            }
          />
        </Routes>
      </MemoryRouter>
    );

    expect(
      screen.getByText('Confirmation non disponible')
    ).toBeInTheDocument();
    expect(
      screen.getByRole('link', { name: /Consulter ma réservation/i })
    ).toHaveAttribute('href', '/booking/lookup');
  });

  it('renders confirmation code and keep-code warning without email claim', () => {
    render(
      <MemoryRouter initialEntries={['/booking/confirmation']}>
        <Routes>
          <Route
            path="/booking/confirmation"
            element={
              <ConfirmationPage
                confirmedDetails={{
                  booking: {
                    bookingId: 12,
                    confirmationCode: 'SECRET-RDV-999',
                    status: 'CONFIRMED',
                    serviceName: 'Inscription',
                    date: '2026-12-12',
                    startTime: '11:00',
                    endTime: '11:30',
                  },
                  fullName: 'Karim Tazi',
                  email: 'karim@example.com',
                  reason: 'Inscription',
                  serviceName: 'Inscription',
                  date: '2026-12-12',
                  startTime: '11:00',
                  endTime: '11:30',
                }}
                onOpenLookupModal={vi.fn()}
              />
            }
          />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText('SECRET-RDV-999')).toBeInTheDocument();
    expect(
      screen.getByText('Conservez ce code, il ne sera plus affiché.')
    ).toBeInTheDocument();
    expect(screen.queryByText(/transmise/i)).not.toBeInTheDocument();
  });
});
