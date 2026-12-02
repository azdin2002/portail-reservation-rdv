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
import { AdminServiceFormPage } from './AdminServiceFormPage';
import { AdminServicesPage } from './AdminServicesPage';
import { AdminSlotFormPage } from './AdminSlotFormPage';
import { AdminSlotsPage } from './AdminSlotsPage';

function makeJsonResponse(status: number, payload: unknown): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: { 'content-type': 'application/json' },
  });
}

describe('Admin services and slots CRUD screens', () => {
  const fetchMock = vi.fn<typeof fetch>();

  beforeEach(() => {
    fetchMock.mockReset();
    vi.stubGlobal('fetch', fetchMock);
    document.cookie = 'XSRF-TOKEN=csrf-crud-token; path=/';
  });

  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
  });

  it('lists active and inactive services and requires confirmation before deactivating', async () => {
    fetchMock
      .mockResolvedValueOnce(
        makeJsonResponse(200, [
          {
            id: 1,
            name: 'Scolarité',
            description: 'Inscriptions',
            timezone: 'Africa/Casablanca',
            active: true,
          },
          {
            id: 2,
            name: 'Ancien service',
            description: null,
            timezone: 'Africa/Casablanca',
            active: false,
          },
        ])
      )
      .mockResolvedValueOnce(
        makeJsonResponse(200, {
          id: 1,
          name: 'Scolarité',
          description: 'Inscriptions',
          timezone: 'Africa/Casablanca',
          active: false,
        })
      );

    render(
      <MemoryRouter initialEntries={['/admin/services']}>
        <Routes>
          <Route path="/admin/services" element={<AdminServicesPage />} />
        </Routes>
      </MemoryRouter>
    );

    await screen.findByText('Scolarité');
    expect(screen.getByText('Ancien service')).toBeInTheDocument();
    expect(screen.getByText('Actif')).toBeInTheDocument();
    expect(screen.getByText('Inactif')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Désactiver/i }));

    expect(screen.getByRole('dialog')).toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledTimes(1);

    fireEvent.click(
      screen.getByRole('button', { name: /Confirmer la désactivation/i })
    );

    await waitFor(() => {
      expect(fetchMock).toHaveBeenCalledTimes(2);
    });

    const [url, init] = fetchMock.mock.calls[1];
    expect(url).toBe('/api/admin/services/1');
    expect(init?.method).toBe('PATCH');
    expect(new Headers(init?.headers).get('X-XSRF-TOKEN')).toBe(
      'csrf-crud-token'
    );
    expect(JSON.parse(String(init?.body))).toEqual({ active: false });
  });

  it('validates service form and explains 409 RESOURCE_CONFLICT on duplicate name', async () => {
    fetchMock.mockResolvedValueOnce(
      makeJsonResponse(409, {
        status: 409,
        code: 'RESOURCE_CONFLICT',
      })
    );

    render(
      <MemoryRouter initialEntries={['/admin/services/new']}>
        <Routes>
          <Route
            path="/admin/services/new"
            element={<AdminServiceFormPage />}
          />
          <Route path="/admin/services" element={<div>ServicesList</div>} />
        </Routes>
      </MemoryRouter>
    );

    fireEvent.click(
      screen.getByRole('button', { name: /Créer le service/i })
    );

    expect(
      await screen.findByText('Veuillez saisir un nom de service.')
    ).toBeInTheDocument();
    expect(fetchMock).not.toHaveBeenCalled();

    fireEvent.change(screen.getByLabelText(/Nom du service/i), {
      target: { value: 'Scolarité' },
    });
    fireEvent.click(
      screen.getByRole('button', { name: /Créer le service/i })
    );

    await waitFor(() => {
      expect(
        screen.getByText(/un service portant ce nom existe déjà/i)
      ).toBeInTheDocument();
    });
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/admin/services',
      expect.objectContaining({ method: 'POST' })
    );
  });

  it('loads admin service slots with FREE, CONFIRMED and inactive statuses and handles 409 on deactivation', async () => {
    fetchMock
      .mockResolvedValueOnce(
        makeJsonResponse(200, {
          id: 5,
          name: 'Orientation',
          description: 'Conseil',
          timezone: 'Africa/Casablanca',
          active: true,
        })
      )
      .mockResolvedValueOnce(
        makeJsonResponse(200, [
          {
            id: 10,
            serviceId: 5,
            date: '2026-12-20',
            startTime: '09:00',
            endTime: '09:30',
            active: true,
            bookingStatus: 'FREE',
          },
          {
            id: 11,
            serviceId: 5,
            date: '2026-12-20',
            startTime: '10:00',
            endTime: '10:30',
            active: true,
            bookingStatus: 'CONFIRMED',
          },
          {
            id: 12,
            serviceId: 5,
            date: '2026-12-20',
            startTime: '11:00',
            endTime: '11:30',
            active: false,
            bookingStatus: 'CANCELLED_HISTORY',
          },
        ])
      )
      .mockResolvedValueOnce(
        makeJsonResponse(409, {
          status: 409,
          code: 'RESOURCE_CONFLICT',
        })
      );

    render(
      <MemoryRouter
        initialEntries={['/admin/services/5/slots?date=2026-12-20']}
      >
        <Routes>
          <Route
            path="/admin/services/:id/slots"
            element={<AdminSlotsPage />}
          />
        </Routes>
      </MemoryRouter>
    );

    await screen.findByText('Actif et libre');
    expect(screen.getByText('Actif et réservé')).toBeInTheDocument();
    expect(
      screen.getByText('Désactivé (annulation antérieure)')
    ).toBeInTheDocument();

    const deactivateButtons = screen.getAllByRole('button', {
      name: /Désactiver/i,
    });
    expect(deactivateButtons[0]).not.toBeDisabled();
    expect(deactivateButtons[1]).toBeDisabled();

    fireEvent.click(deactivateButtons[0]);
    expect(screen.getByRole('dialog')).toBeInTheDocument();

    fireEvent.click(
      screen.getByRole('button', { name: /Confirmer la désactivation/i })
    );

    await waitFor(() => {
      expect(
        screen.getByText(/possède une réservation confirmée/i)
      ).toBeInTheDocument();
    });
  });

  it('validates slot endTime after startTime and explains 409 SLOT_OVERLAP', async () => {
    fetchMock
      .mockResolvedValueOnce(
        makeJsonResponse(200, [
          {
            id: 3,
            name: 'Scolarité',
            description: null,
            timezone: 'Africa/Casablanca',
            active: true,
          },
        ])
      )
      .mockResolvedValueOnce(
        makeJsonResponse(409, {
          status: 409,
          code: 'SLOT_OVERLAP',
        })
      );

    render(
      <MemoryRouter
        initialEntries={['/admin/slots/new?serviceId=3&date=2099-12-20']}
      >
        <Routes>
          <Route path="/admin/slots/new" element={<AdminSlotFormPage />} />
        </Routes>
      </MemoryRouter>
    );

    await screen.findByDisplayValue('2099-12-20');

    fireEvent.change(screen.getByLabelText(/Heure de début/i), {
      target: { value: '10:00' },
    });
    fireEvent.change(screen.getByLabelText(/Heure de fin/i), {
      target: { value: '09:30' },
    });
    fireEvent.click(
      screen.getByRole('button', { name: /Créer le créneau/i })
    );

    expect(
      await screen.findByText(
        'L’heure de fin doit être postérieure à l’heure de début.'
      )
    ).toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledTimes(1);

    fireEvent.change(screen.getByLabelText(/Heure de fin/i), {
      target: { value: '10:30' },
    });
    fireEvent.click(
      screen.getByRole('button', { name: /Créer le créneau/i })
    );

    await waitFor(() => {
      expect(
        screen.getByText(/chevauche un créneau actif existant/i)
      ).toBeInTheDocument();
    });
    expect(fetchMock).toHaveBeenLastCalledWith(
      '/api/admin/slots',
      expect.objectContaining({ method: 'POST' })
    );
  });

  it('locks schedule and deactivation fields when editing a CONFIRMED slot and explains why', async () => {
    fetchMock
      .mockResolvedValueOnce(
        makeJsonResponse(200, [
          {
            id: 3,
            name: 'Scolarité',
            description: null,
            timezone: 'Africa/Casablanca',
            active: true,
          },
        ])
      )
      .mockResolvedValueOnce(
        makeJsonResponse(200, {
          id: 77,
          serviceId: 3,
          date: '2099-12-20',
          startTime: '14:00',
          endTime: '14:30',
          active: true,
          bookingStatus: 'CONFIRMED',
        })
      );

    render(
      <MemoryRouter initialEntries={['/admin/slots/77/edit']}>
        <Routes>
          <Route
            path="/admin/slots/:id/edit"
            element={<AdminSlotFormPage />}
          />
        </Routes>
      </MemoryRouter>
    );

    await screen.findByDisplayValue('14:00');
    expect(
      screen.getByText(/réservation confirmée : la date, les horaires et la désactivation sont verrouillés/i)
    ).toBeInTheDocument();

    expect(screen.getByLabelText(/Date/i)).toBeDisabled();
    expect(screen.getByLabelText(/Heure de début/i)).toBeDisabled();
    expect(screen.getByLabelText(/Heure de fin/i)).toBeDisabled();
    expect(screen.getByLabelText(/Créneau actif/i)).toBeDisabled();
    expect(
      screen.getByRole('button', { name: /Enregistrer les modifications/i })
    ).toBeDisabled();
  });

  it('sends only changed fields on PATCH for service and slot edits and handles concurrent 409', async () => {
    fetchMock
      .mockResolvedValueOnce(
        makeJsonResponse(200, {
          id: 1,
          name: 'Scolarité',
          description: 'Ancienne description',
          timezone: 'Africa/Casablanca',
          active: true,
        })
      )
      .mockResolvedValueOnce(
        makeJsonResponse(200, {
          id: 1,
          name: 'Scolarité',
          description: 'Nouvelle description',
          timezone: 'Africa/Casablanca',
          active: true,
        })
      );

    render(
      <MemoryRouter initialEntries={['/admin/services/1/edit']}>
        <Routes>
          <Route
            path="/admin/services/:id/edit"
            element={<AdminServiceFormPage />}
          />
          <Route path="/admin/services" element={<div>ServicesList</div>} />
        </Routes>
      </MemoryRouter>
    );

    await screen.findByDisplayValue('Scolarité');
    const saveServiceBtn = screen.getByRole('button', {
      name: /Enregistrer les modifications/i,
    });
    expect(saveServiceBtn).toBeDisabled();

    fireEvent.change(screen.getByLabelText(/Description/i), {
      target: { value: 'Nouvelle description' },
    });
    expect(saveServiceBtn).not.toBeDisabled();
    fireEvent.click(saveServiceBtn);

    await waitFor(() => {
      expect(screen.getByText('ServicesList')).toBeInTheDocument();
    });

    const [svcUrl, svcInit] = fetchMock.mock.calls[1];
    expect(svcUrl).toBe('/api/admin/services/1');
    expect(svcInit?.method).toBe('PATCH');
    expect(JSON.parse(String(svcInit?.body))).toEqual({
      description: 'Nouvelle description',
    });

    cleanup();
    fetchMock.mockReset();

    fetchMock
      .mockResolvedValueOnce(
        makeJsonResponse(200, [
          {
            id: 3,
            name: 'Scolarité',
            description: null,
            timezone: 'Africa/Casablanca',
            active: true,
          },
        ])
      )
      .mockResolvedValueOnce(
        makeJsonResponse(200, {
          id: 78,
          serviceId: 3,
          date: '2099-12-20',
          startTime: '14:00',
          endTime: '14:30',
          active: true,
          bookingStatus: 'FREE',
        })
      )
      .mockResolvedValueOnce(
        makeJsonResponse(409, {
          status: 409,
          code: 'RESOURCE_CONFLICT',
        })
      );

    render(
      <MemoryRouter initialEntries={['/admin/slots/78/edit']}>
        <Routes>
          <Route
            path="/admin/slots/:id/edit"
            element={<AdminSlotFormPage />}
          />
        </Routes>
      </MemoryRouter>
    );

    await screen.findByDisplayValue('14:30');
    const saveSlotBtn = screen.getByRole('button', {
      name: /Enregistrer les modifications/i,
    });
    expect(saveSlotBtn).toBeDisabled();

    fireEvent.change(screen.getByLabelText(/Heure de fin/i), {
      target: { value: '15:00' },
    });
    expect(saveSlotBtn).not.toBeDisabled();
    fireEvent.click(saveSlotBtn);

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent(/possède déjà une réservation confirmée/i);

    const [slotUrl, slotInit] = fetchMock.mock.calls[2];
    expect(slotUrl).toBe('/api/admin/slots/78');
    expect(slotInit?.method).toBe('PATCH');
    expect(JSON.parse(String(slotInit?.body))).toEqual({
      endTime: '15:00',
    });
  });
});
