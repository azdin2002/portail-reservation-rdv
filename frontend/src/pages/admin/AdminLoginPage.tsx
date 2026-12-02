import React, { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../../contexts/AuthContext';
import { isApiError } from '../../services/api';

interface LoginLocationState {
  from?: {
    pathname?: string;
    search?: string;
    hash?: string;
  };
}

interface LoginFieldErrors {
  username?: string;
  password?: string;
}

export const AdminLoginPage: React.FC = () => {
  const { status, sessionNotice, login, clearSessionNotice } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<LoginFieldErrors>({});
  const [formError, setFormError] = useState<string | null>(null);

  const locationState = location.state as LoginLocationState | null;
  const fromPath = locationState?.from?.pathname;
  const redirectTarget =
    fromPath && fromPath.startsWith('/admin') && fromPath !== '/admin/login'
      ? `${fromPath}${locationState?.from?.search ?? ''}${locationState?.from?.hash ?? ''}`
      : '/admin';

  if (status === 'loading') {
    return (
      <div className="w-full max-w-[520px] mx-auto px-6 py-16">
        <div
          role="status"
          aria-live="polite"
          className="bg-surface-container-lowest rounded-2xl p-8 shadow-sm text-center space-y-3"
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

  if (status === 'authenticated') {
    return <Navigate to={redirectTarget} replace />;
  }

  const validate = (): LoginFieldErrors => {
    const errors: LoginFieldErrors = {};
    const trimmedUsername = username.trim();

    if (!trimmedUsername) {
      errors.username = 'Veuillez saisir votre nom d’utilisateur.';
    } else if (trimmedUsername.length < 3) {
      errors.username =
        'Le nom d’utilisateur doit contenir au moins 3 caractères.';
    } else if (trimmedUsername.length > 80) {
      errors.username =
        'Le nom d’utilisateur ne doit pas dépasser 80 caractères.';
    }

    if (!password.trim()) {
      errors.password = 'Veuillez saisir votre mot de passe.';
    } else if (password.length > 255) {
      errors.password =
        'Le mot de passe ne doit pas dépasser 255 caractères.';
    }

    return errors;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) {
      return;
    }

    setFormError(null);
    clearSessionNotice();

    const validationErrors = validate();
    if (validationErrors.username || validationErrors.password) {
      setFieldErrors(validationErrors);
      return;
    }

    setFieldErrors({});
    setSubmitting(true);

    try {
      await login({
        username: username.trim(),
        password,
      });
      navigate(redirectTarget, { replace: true });
    } catch (err) {
      if (isApiError(err)) {
        if (err.status === 401) {
          setFormError(
            'Identifiants invalides. Vérifiez votre nom d’utilisateur et votre mot de passe.'
          );
        } else if (err.status === 400 && err.errors.length > 0) {
          const nextFieldErrors: LoginFieldErrors = {};
          const unmapped: string[] = [];
          for (const item of err.errors) {
            if (item.field === 'username') {
              nextFieldErrors.username = item.message;
            } else if (item.field === 'password') {
              nextFieldErrors.password = item.message;
            } else {
              unmapped.push(item.message);
            }
          }
          setFieldErrors(nextFieldErrors);
          if (unmapped.length > 0) {
            setFormError(unmapped.join(' '));
          } else if (!nextFieldErrors.username && !nextFieldErrors.password) {
            setFormError(err.userMessage);
          }
        } else {
          setFormError(err.userMessage);
        }
      } else {
        setFormError('Une erreur inattendue est survenue. Veuillez réessayer.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="w-full max-w-[520px] mx-auto px-6 py-12">
      <div className="mb-6 flex items-center justify-between gap-4">
        <Link
          to="/"
          className="inline-flex items-center gap-2 h-10 px-4 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md transition-colors"
        >
          <span className="material-symbols-outlined text-[18px]">
            arrow_back
          </span>
          <span>Retour à l&apos;accueil</span>
        </Link>
      </div>

      <div className="bg-surface-container-lowest rounded-2xl p-6 sm:p-8 shadow-md space-y-6">
        <div className="space-y-2">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-surface-container-high text-primary font-label-sm text-label-sm">
            <span className="material-symbols-outlined text-[16px] text-secondary">
              admin_panel_settings
            </span>
            <span>Espace administrateur</span>
          </div>
          <h1 className="font-headline-md text-headline-md text-primary font-bold">
            Connexion administrateur
          </h1>
          <p className="font-body-md text-body-md text-on-surface-variant">
            Authentifiez-vous pour gérer les services et les créneaux du portail.
          </p>
        </div>

        {sessionNotice && !formError && (
          <div
            role="status"
            aria-live="polite"
            className="p-4 rounded-xl bg-surface-container text-on-surface font-body-md text-body-md flex items-center gap-2.5"
          >
            <span className="material-symbols-outlined text-[20px] text-secondary shrink-0">
              info
            </span>
            <span>{sessionNotice}</span>
          </div>
        )}

        {formError && (
          <div
            role="alert"
            className="p-4 rounded-xl bg-error-container text-on-error-container font-body-md text-body-md flex items-start gap-2.5"
          >
            <span className="material-symbols-outlined text-[20px] shrink-0 mt-0.5">
              error
            </span>
            <span>{formError}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-5" noValidate>
          <div className="space-y-2">
            <label
              htmlFor="admin-username"
              className="block font-label-md text-label-md text-on-surface font-semibold"
            >
              Nom d&apos;utilisateur
            </label>
            <input
              id="admin-username"
              name="username"
              type="text"
              autoComplete="username"
              maxLength={80}
              value={username}
              onChange={(e) => {
                setUsername(e.target.value);
                if (fieldErrors.username) {
                  setFieldErrors((prev) => ({ ...prev, username: undefined }));
                }
              }}
              aria-invalid={Boolean(fieldErrors.username)}
              aria-describedby={
                fieldErrors.username ? 'admin-username-error' : undefined
              }
              className="w-full h-12 px-4 rounded-xl bg-surface-container-low text-on-surface font-body-md text-body-md focus:bg-surface-container-lowest focus:outline-none focus:ring-2 focus:ring-secondary/40"
              required
            />
            {fieldErrors.username && (
              <p
                id="admin-username-error"
                role="alert"
                className="text-error font-body-md text-[13px]"
              >
                {fieldErrors.username}
              </p>
            )}
          </div>

          <div className="space-y-2">
            <label
              htmlFor="admin-password"
              className="block font-label-md text-label-md text-on-surface font-semibold"
            >
              Mot de passe
            </label>
            <input
              id="admin-password"
              name="password"
              type="password"
              autoComplete="current-password"
              maxLength={255}
              value={password}
              onChange={(e) => {
                setPassword(e.target.value);
                if (fieldErrors.password) {
                  setFieldErrors((prev) => ({ ...prev, password: undefined }));
                }
              }}
              aria-invalid={Boolean(fieldErrors.password)}
              aria-describedby={
                fieldErrors.password ? 'admin-password-error' : undefined
              }
              className="w-full h-12 px-4 rounded-xl bg-surface-container-low text-on-surface font-body-md text-body-md focus:bg-surface-container-lowest focus:outline-none focus:ring-2 focus:ring-secondary/40"
              required
            />
            {fieldErrors.password && (
              <p
                id="admin-password-error"
                role="alert"
                className="text-error font-body-md text-[13px]"
              >
                {fieldErrors.password}
              </p>
            )}
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="w-full h-12 px-6 rounded-xl bg-primary hover:bg-secondary disabled:opacity-60 text-on-primary font-label-lg text-label-lg transition-colors flex items-center justify-center gap-2 cursor-pointer"
          >
            {submitting ? (
              <>
                <span className="material-symbols-outlined text-[20px] animate-spin">
                  progress_activity
                </span>
                <span>Connexion en cours...</span>
              </>
            ) : (
              <>
                <span className="material-symbols-outlined text-[20px]">
                  login
                </span>
                <span>Se connecter</span>
              </>
            )}
          </button>
        </form>
      </div>
    </div>
  );
};
