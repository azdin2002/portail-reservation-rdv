import React from 'react';
import { Link, Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../contexts/AuthContext';

export const ProtectedRoute: React.FC = () => {
  const { status, authError, refreshAuth } = useAuth();
  const location = useLocation();

  if (status === 'loading') {
    return (
      <div className="min-h-screen bg-background flex items-center justify-center px-6">
        <div
          role="status"
          aria-live="polite"
          className="bg-surface-container-lowest rounded-2xl p-8 shadow-sm text-center space-y-3 max-w-md w-full"
        >
          <span className="material-symbols-outlined text-[32px] text-secondary animate-spin inline-block">
            progress_activity
          </span>
          <p className="font-body-md text-body-md text-on-surface-variant">
            Vérification de la session administrateur...
          </p>
        </div>
      </div>
    );
  }

  if (status === 'error') {
    return (
      <div className="min-h-screen bg-background flex items-center justify-center px-6">
        <div
          role="alert"
          className="bg-surface-container-lowest rounded-2xl p-8 shadow-md max-w-lg w-full space-y-5"
        >
          <div className="flex items-start gap-3 text-on-error-container bg-error-container p-4 rounded-xl">
            <span className="material-symbols-outlined text-[24px] shrink-0">
              error
            </span>
            <p className="font-body-md text-body-md font-medium">
              {authError ??
                'Impossible de vérifier la session administrateur.'}
            </p>
          </div>
          <div className="flex flex-wrap items-center justify-end gap-3">
            <Link
              to="/"
              className="h-10 px-4 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md inline-flex items-center gap-2"
            >
              <span>Retour à l&apos;accueil</span>
            </Link>
            <button
              type="button"
              onClick={() => void refreshAuth()}
              className="h-10 px-5 rounded-xl bg-primary hover:bg-secondary text-on-primary font-label-md text-label-md transition-colors cursor-pointer"
            >
              Réessayer
            </button>
          </div>
        </div>
      </div>
    );
  }

  if (status === 'unauthenticated') {
    return <Navigate to="/admin/login" state={{ from: location }} replace />;
  }

  return <Outlet />;
};
