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
import { AdminLayout } from '../../components/AdminLayout';
import { ProtectedRoute } from '../../components/ProtectedRoute';
import { AuthProvider } from '../../contexts/AuthContext';
import { fetchAdminServices } from '../../services/api';
import { AdminDashboardPage } from './AdminDashboardPage';
import { AdminLoginPage } from './AdminLoginPage';

function makeJsonResponse(status: number, payload: unknown): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: { 'content-type': 'application/json' },
  });
}

function renderAdminApp(initialEntries: string[] = ['/admin']) {
  return render(
    <MemoryRouter initialEntries={initialEntries}>
      <AuthProvider>
        <Routes>
          <Route path="/admin/login" element={<AdminLoginPage />} />
          <Route path="/admin" element={<ProtectedRoute />}>
            <Route element={<AdminLayout />}>
              <Route index element={<AdminDashboardPage />} />
              <Route
                path="probe"
                element={
                  <button
                    type="button"
                    onClick={() => {
                      void fetchAdminServices().catch(() => undefined);
                    }}
                  >
                    Charger services admin
                  </button>
                }
              />
            </Route>
          </Route>
        </Routes>
      </AuthProvider>
    </MemoryRouter>
  );
}

describe('Admin authentication, guard, CSRF and logout', () => {
  const fetchMock = vi.fn<typeof fetch>();

  beforeEach(() => {
    fetchMock.mockReset();
    vi.stubGlobal('fetch', fetchMock);
    document.cookie =
      'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
  });

  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
  });

  it('calls GET /api/admin/me at load and redirects unauthenticated user to /admin/login', async () => {
    fetchMock.mockResolvedValueOnce(
      makeJsonResponse(401, { status: 401, code: 'UNAUTHORIZED' })
    );

    renderAdminApp(['/admin']);

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: /Connexion administrateur/i })
      ).toBeInTheDocument();
    });

    expect(fetchMock).toHaveBeenCalledWith(
      '/api/admin/me',
      expect.objectContaining({
        method: 'GET',
        credentials: 'same-origin',
      })
    );
  });

  it('shows error state with retry button when /api/admin/me fails with 503', async () => {
    fetchMock
      .mockResolvedValueOnce(
        makeJsonResponse(503, { status: 503, code: 'SERVICE_UNAVAILABLE' })
      )
      .mockResolvedValueOnce(makeJsonResponse(200, { username: 'admin1' }));

    renderAdminApp(['/admin']);

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent(/temporairement indisponible/i);

    fireEvent.click(screen.getByRole('button', { name: /Réessayer/i }));

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: /Tableau de bord administrateur/i })
      ).toBeInTheDocument();
    });
    expect(screen.getByText(/Bienvenue, admin1/i)).toBeInTheDocument();
  });

  it('validates login fields client-side before sending request', async () => {
    fetchMock.mockResolvedValueOnce(
      makeJsonResponse(401, { status: 401, code: 'UNAUTHORIZED' })
    );

    renderAdminApp(['/admin/login']);

    await screen.findByRole('heading', { name: /Connexion administrateur/i });

    fireEvent.change(screen.getByLabelText(/Nom d'utilisateur/i), {
      target: { value: 'ab' },
    });
    fireEvent.change(screen.getByLabelText(/Mot de passe/i), {
      target: { value: '   ' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Se connecter/i }));

    const alerts = await screen.findAllByRole('alert');
    expect(alerts.map((a) => a.textContent)).toEqual(
      expect.arrayContaining([
        'Le nom d’utilisateur doit contenir au moins 3 caractères.',
        'Veuillez saisir votre mot de passe.',
      ])
    );
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('sends X-XSRF-TOKEN on login, redirects to /admin, and logs out with CSRF', async () => {
    document.cookie = 'XSRF-TOKEN=csrf-token-abc; path=/';
    fetchMock
      .mockResolvedValueOnce(
        makeJsonResponse(401, { status: 401, code: 'UNAUTHORIZED' })
      )
      .mockResolvedValueOnce(makeJsonResponse(200, { username: 'admin_fpl' }))
      .mockResolvedValueOnce(new Response(null, { status: 204 }));

    renderAdminApp(['/admin']);

    await screen.findByRole('heading', { name: /Connexion administrateur/i });

    fireEvent.change(screen.getByLabelText(/Nom d'utilisateur/i), {
      target: { value: 'admin_fpl' },
    });
    fireEvent.change(screen.getByLabelText(/Mot de passe/i), {
      target: { value: 'secret-password' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Se connecter/i }));

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: /Tableau de bord administrateur/i })
      ).toBeInTheDocument();
    });

    const [, loginCall] = fetchMock.mock.calls;
    expect(loginCall[0]).toBe('/api/admin/login');
    expect(loginCall[1]?.method).toBe('POST');
    expect(loginCall[1]?.credentials).toBe('same-origin');
    expect(new Headers(loginCall[1]?.headers).get('X-XSRF-TOKEN')).toBe(
      'csrf-token-abc'
    );

    expect(screen.getByText('admin_fpl')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Déconnexion/i }));

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: /Connexion administrateur/i })
      ).toBeInTheDocument();
    });

    const logoutCall = fetchMock.mock.calls[2];
    expect(logoutCall[0]).toBe('/api/admin/logout');
    expect(logoutCall[1]?.method).toBe('POST');
    expect(new Headers(logoutCall[1]?.headers).get('X-XSRF-TOKEN')).toBe(
      'csrf-token-abc'
    );
  });

  it('displays generic error on 401 login failure and patience message on 429', async () => {
    fetchMock
      .mockResolvedValueOnce(
        makeJsonResponse(401, { status: 401, code: 'UNAUTHORIZED' })
      )
      .mockResolvedValueOnce(
        makeJsonResponse(401, { status: 401, code: 'UNAUTHORIZED' })
      )
      .mockResolvedValueOnce(
        makeJsonResponse(429, { status: 429, code: 'RATE_LIMIT_EXCEEDED' })
      );

    renderAdminApp(['/admin/login']);
    await screen.findByRole('heading', { name: /Connexion administrateur/i });

    fireEvent.change(screen.getByLabelText(/Nom d'utilisateur/i), {
      target: { value: 'admin' },
    });
    fireEvent.change(screen.getByLabelText(/Mot de passe/i), {
      target: { value: 'bad-password' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Se connecter/i }));

    const invalidAlert = await screen.findByRole('alert');
    expect(invalidAlert).toHaveTextContent(/Identifiants invalides/i);

    fireEvent.click(screen.getByRole('button', { name: /Se connecter/i }));

    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent(/patienter/i);
    });
  });

  it('redirects to /admin/login when an admin API call returns 401 (expired session)', async () => {
    fetchMock
      .mockResolvedValueOnce(makeJsonResponse(200, { username: 'admin1' }))
      .mockResolvedValueOnce(
        makeJsonResponse(401, { status: 401, code: 'UNAUTHORIZED' })
      );

    renderAdminApp(['/admin/probe']);

    const probeBtn = await screen.findByRole('button', {
      name: /Charger services admin/i,
    });
    fireEvent.click(probeBtn);

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: /Connexion administrateur/i })
      ).toBeInTheDocument();
    });
    expect(
      screen.getByText(/Votre session a expiré\. Veuillez vous reconnecter\./i)
    ).toBeInTheDocument();
  });
});
