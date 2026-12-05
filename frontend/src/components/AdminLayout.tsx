import React, { useState } from 'react';
import { Link, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../contexts/AuthContext';
import { isApiError } from '../services/api';

export const AdminLayout: React.FC = () => {
  const { user, logout } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();

  const [loggingOut, setLoggingOut] = useState(false);
  const [logoutError, setLogoutError] = useState<string | null>(null);

  const isDashboard = location.pathname === '/admin';
  const isServices =
    location.pathname.startsWith('/admin/services') ||
    location.pathname.startsWith('/admin/slots');

  const handleLogout = async () => {
    if (loggingOut) {
      return;
    }
    setLoggingOut(true);
    setLogoutError(null);
    try {
      await logout();
      navigate('/admin/login', { replace: true });
    } catch (err) {
      setLogoutError(
        isApiError(err)
          ? err.userMessage
          : 'Impossible de vous déconnecter pour le moment.'
      );
    } finally {
      setLoggingOut(false);
    }
  };

  return (
    <div className="min-h-screen flex flex-col bg-background font-body-md text-on-surface antialiased">
      <header className="w-full bg-surface-container-lowest border-b border-surface-container-high sticky top-0 z-40">
        <div className="max-w-[1400px] mx-auto h-16 px-4 sm:px-6 lg:px-10 flex items-center justify-between gap-4">
          <Link to="/admin" className="flex items-center gap-3 shrink-0">
            <div className="w-9 h-9 rounded-lg bg-primary-container flex items-center justify-center text-on-primary shadow-sm">
              <span className="material-symbols-outlined text-[20px]">
                admin_panel_settings
              </span>
            </div>
            <div className="flex flex-col">
              <span className="font-title-md text-title-md text-primary leading-tight">
                Portail Rendez-vous
              </span>
              <span className="font-label-sm text-label-sm text-on-surface-variant">
                Administration
              </span>
            </div>
          </Link>

          <div className="flex items-center gap-3">
            {user && (
              <div className="hidden sm:inline-flex items-center gap-2 px-3 py-1.5 rounded-full bg-surface-container text-on-surface font-label-md text-label-md">
                <span className="material-symbols-outlined text-[18px] text-secondary">
                  person
                </span>
                <span>{user.username}</span>
              </div>
            )}

            <Link
              to="/"
              className="hidden md:inline-flex items-center gap-1.5 h-10 px-3.5 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md transition-colors"
            >
              <span className="material-symbols-outlined text-[18px]">
                open_in_new
              </span>
              <span>Portail public</span>
            </Link>

            <button
              type="button"
              onClick={() => void handleLogout()}
              disabled={loggingOut}
              className="inline-flex items-center gap-2 h-10 px-4 rounded-xl bg-error-container hover:opacity-90 disabled:opacity-60 text-on-error-container font-label-md text-label-md transition-opacity cursor-pointer"
            >
              <span className="material-symbols-outlined text-[18px]">
                logout
              </span>
              <span>{loggingOut ? 'Déconnexion...' : 'Déconnexion'}</span>
            </button>
          </div>
        </div>
      </header>

      <div className="flex-1 max-w-[1400px] w-full mx-auto px-4 sm:px-6 lg:px-10 py-6 flex flex-col lg:flex-row gap-6">
        <aside className="lg:w-64 shrink-0">
          <nav
            aria-label="Navigation administration"
            className="bg-surface-container-lowest rounded-2xl p-3 shadow-sm flex flex-row lg:flex-col gap-1.5 overflow-x-auto"
          >
            <Link
              to="/admin"
              aria-current={isDashboard ? 'page' : undefined}
              className={
                isDashboard
                  ? 'inline-flex items-center gap-2.5 px-4 py-2.5 rounded-xl bg-primary text-on-primary font-label-md text-label-md shrink-0'
                  : 'inline-flex items-center gap-2.5 px-4 py-2.5 rounded-xl text-on-surface-variant hover:bg-surface-container-low hover:text-on-surface font-label-md text-label-md transition-colors shrink-0'
              }
            >
              <span className="material-symbols-outlined text-[20px]">
                dashboard
              </span>
              <span>Tableau de bord</span>
            </Link>

            <Link
              to="/admin/services"
              aria-current={isServices ? 'page' : undefined}
              className={
                isServices
                  ? 'inline-flex items-center gap-2.5 px-4 py-2.5 rounded-xl bg-primary text-on-primary font-label-md text-label-md shrink-0'
                  : 'inline-flex items-center gap-2.5 px-4 py-2.5 rounded-xl text-on-surface-variant hover:bg-surface-container-low hover:text-on-surface font-label-md text-label-md transition-colors shrink-0'
              }
            >
              <span className="material-symbols-outlined text-[20px]">
                category
              </span>
              <span>Services</span>
            </Link>

            <Link
              to="/"
              className="md:hidden inline-flex items-center gap-2.5 px-4 py-2.5 rounded-xl text-on-surface-variant hover:bg-surface-container-low hover:text-on-surface font-label-md text-label-md transition-colors shrink-0"
            >
              <span className="material-symbols-outlined text-[20px]">
                open_in_new
              </span>
              <span>Portail public</span>
            </Link>
          </nav>
        </aside>

        <main className="flex-1 min-w-0 space-y-6">
          {logoutError && (
            <div
              role="alert"
              className="p-4 rounded-xl bg-error-container text-on-error-container font-body-md text-body-md flex items-center gap-2.5"
            >
              <span className="material-symbols-outlined text-[20px] shrink-0">
                error
              </span>
              <span>{logoutError}</span>
            </div>
          )}

          <Outlet />
        </main>
      </div>
    </div>
  );
};
