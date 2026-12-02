import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  createAdminService,
  fetchAdminServiceById,
  isApiError,
  updateAdminService,
} from '../../services/api';
import {
  AdminServiceResponse,
  ServicePatchRequest,
} from '../../types/api';

const FALLBACK_TIMEZONES = [
  'Africa/Casablanca',
  'UTC',
  'Europe/Paris',
  'Europe/London',
  'Europe/Madrid',
  'America/New_York',
  'America/Toronto',
  'Asia/Dubai',
];

function getTimezoneOptions(currentTimezone?: string): string[] {
  let zones: string[] = [];
  const intlWithSupported = Intl as unknown as {
    supportedValuesOf?: (key: string) => string[];
  };
  if (typeof intlWithSupported.supportedValuesOf === 'function') {
    try {
      zones = intlWithSupported.supportedValuesOf('timeZone');
    } catch {
      zones = [];
    }
  }
  const merged = new Set<string>([
    'Africa/Casablanca',
    ...(currentTimezone ? [currentTimezone] : []),
    ...(zones.length > 0 ? zones : FALLBACK_TIMEZONES),
  ]);
  return Array.from(merged);
}

interface ServiceFormErrors {
  name?: string;
  description?: string;
  timezone?: string;
}

export const AdminServiceFormPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();

  const isEdit = Boolean(id);
  const serviceId = id ? Number(id) : NaN;

  const [loading, setLoading] = useState(isEdit);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [originalService, setOriginalService] =
    useState<AdminServiceResponse | null>(null);

  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [timezone, setTimezone] = useState('Africa/Casablanca');
  const [active, setActive] = useState(true);

  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<ServiceFormErrors>({});
  const [formError, setFormError] = useState<string | null>(null);

  const loadService = useCallback(async () => {
    if (!isEdit) {
      return;
    }
    if (!Number.isInteger(serviceId) || serviceId <= 0) {
      setLoadError('Identifiant de service invalide.');
      setLoading(false);
      return;
    }
    setLoading(true);
    setLoadError(null);
    try {
      const data = await fetchAdminServiceById(serviceId);
      setOriginalService(data);
      setName(data.name);
      setDescription(data.description ?? '');
      setTimezone(data.timezone);
      setActive(data.active);
    } catch (err) {
      setLoadError(
        isApiError(err)
          ? err.userMessage
          : 'Impossible de charger les informations du service.'
      );
    } finally {
      setLoading(false);
    }
  }, [isEdit, serviceId]);

  useEffect(() => {
    void loadService();
  }, [loadService]);

  const timezoneOptions = useMemo(
    () => getTimezoneOptions(timezone),
    [timezone]
  );

  const servicePatchPayload = useMemo<ServicePatchRequest>(() => {
    if (!originalService) {
      return {};
    }
    const patch: ServicePatchRequest = {};
    const trimmedName = name.trim();
    const trimmedDescription = description.trim();
    const trimmedTimezone = timezone.trim();

    if (trimmedName !== originalService.name) {
      patch.name = trimmedName;
    }
    if (trimmedDescription !== (originalService.description ?? '')) {
      patch.description = trimmedDescription;
    }
    if (trimmedTimezone !== originalService.timezone) {
      patch.timezone = trimmedTimezone;
    }
    if (active !== originalService.active) {
      patch.active = active;
    }
    return patch;
  }, [originalService, name, description, timezone, active]);

  const hasChanges = !isEdit || Object.keys(servicePatchPayload).length > 0;

  const validate = (): ServiceFormErrors => {
    const errors: ServiceFormErrors = {};
    const trimmedName = name.trim();
    const trimmedDescription = description.trim();
    const trimmedTimezone = timezone.trim();

    if (!trimmedName) {
      errors.name = 'Veuillez saisir un nom de service.';
    } else if (trimmedName.length > 100) {
      errors.name = 'Le nom du service ne doit pas dépasser 100 caractères.';
    }

    if (trimmedDescription.length > 255) {
      errors.description =
        'La description ne doit pas dépasser 255 caractères.';
    }

    if (!trimmedTimezone) {
      errors.timezone = 'Veuillez sélectionner un fuseau horaire.';
    } else if (trimmedTimezone.length > 64) {
      errors.timezone =
        'Le fuseau horaire ne doit pas dépasser 64 caractères.';
    }

    return errors;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (submitting) {
      return;
    }

    setFormError(null);
    const validationErrors = validate();
    if (
      validationErrors.name ||
      validationErrors.description ||
      validationErrors.timezone
    ) {
      setFieldErrors(validationErrors);
      return;
    }

    setFieldErrors({});
    if (isEdit && Object.keys(servicePatchPayload).length === 0) {
      return;
    }
    setSubmitting(true);

    const trimmedName = name.trim();
    const trimmedDescription = description.trim();
    const trimmedTimezone = timezone.trim();

    try {
      if (isEdit) {
        const updated = await updateAdminService(serviceId, servicePatchPayload);
        navigate('/admin/services', {
          replace: true,
          state: {
            successMessage: `Le service « ${updated.name} » a été mis à jour.`,
          },
        });
      } else {
        const created = await createAdminService({
          name: trimmedName,
          description: trimmedDescription || null,
          timezone: trimmedTimezone,
        });
        navigate('/admin/services', {
          replace: true,
          state: {
            successMessage: `Le service « ${created.name} » a été créé.`,
          },
        });
      }
    } catch (err) {
      if (isApiError(err)) {
        if (err.status === 409 && err.code === 'RESOURCE_CONFLICT') {
          setFieldErrors({ name: 'Un service porte déjà ce nom.' });
          setFormError(
            'Conflit : un service portant ce nom existe déjà. Veuillez choisir un autre nom.'
          );
        } else if (err.status === 400 && err.errors.length > 0) {
          const nextFieldErrors: ServiceFormErrors = {};
          const unmapped: string[] = [];
          for (const item of err.errors) {
            if (item.field === 'name') {
              nextFieldErrors.name = item.message;
            } else if (item.field === 'description') {
              nextFieldErrors.description = item.message;
            } else if (item.field === 'timezone') {
              nextFieldErrors.timezone = item.message;
            } else {
              unmapped.push(item.message);
            }
          }
          setFieldErrors(nextFieldErrors);
          if (unmapped.length > 0) {
            setFormError(unmapped.join(' '));
          } else if (
            !nextFieldErrors.name &&
            !nextFieldErrors.description &&
            !nextFieldErrors.timezone
          ) {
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
    <div className="max-w-[760px] space-y-6">
      <div className="flex items-center justify-between gap-4">
        <div>
          <h1 className="font-headline-md text-headline-md text-primary font-bold">
            {isEdit ? 'Modifier un service' : 'Créer un service'}
          </h1>
          <p className="font-body-md text-body-md text-on-surface-variant mt-1">
            {isEdit
              ? 'Mettez à jour les informations ou le statut du service.'
              : 'Renseignez les informations du nouveau service à proposer.'}
          </p>
        </div>

        <Link
          to="/admin/services"
          className="inline-flex items-center gap-2 h-10 px-4 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md transition-colors shrink-0"
        >
          <span className="material-symbols-outlined text-[18px]">
            arrow_back
          </span>
          <span>Retour aux services</span>
        </Link>
      </div>

      {loading && (
        <div
          role="status"
          aria-live="polite"
          className="bg-surface-container-lowest rounded-2xl p-10 text-center shadow-sm text-on-surface-variant font-body-md"
        >
          Chargement du service...
        </div>
      )}

      {!loading && loadError && (
        <div
          role="alert"
          className="bg-error-container text-on-error-container rounded-2xl p-6 flex flex-col sm:flex-row sm:items-center justify-between gap-4"
        >
          <div className="flex items-center gap-3">
            <span className="material-symbols-outlined text-[24px]">error</span>
            <p className="font-body-md text-body-md font-medium">{loadError}</p>
          </div>
          <button
            type="button"
            onClick={() => void loadService()}
            className="h-10 px-5 rounded-xl bg-primary text-on-primary hover:bg-secondary font-label-md text-label-md transition-colors cursor-pointer shrink-0"
          >
            Réessayer
          </button>
        </div>
      )}

      {!loading && !loadError && (
        <div className="bg-surface-container-lowest rounded-2xl p-6 sm:p-8 shadow-sm space-y-6">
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
                htmlFor="service-name"
                className="block font-label-md text-label-md text-on-surface font-semibold"
              >
                Nom du service
              </label>
              <input
                id="service-name"
                name="name"
                type="text"
                maxLength={100}
                value={name}
                onChange={(e) => {
                  setName(e.target.value);
                  if (fieldErrors.name) {
                    setFieldErrors((prev) => ({ ...prev, name: undefined }));
                  }
                }}
                aria-invalid={Boolean(fieldErrors.name)}
                aria-describedby={
                  fieldErrors.name ? 'service-name-error' : undefined
                }
                placeholder="Ex. : Service Scolarité"
                className="w-full h-12 px-4 rounded-xl bg-surface-container-low text-on-surface font-body-md text-body-md focus:bg-surface-container-lowest focus:outline-none focus:ring-2 focus:ring-secondary/40"
                required
              />
              {fieldErrors.name && (
                <p
                  id="service-name-error"
                  role="alert"
                  className="text-error font-body-md text-[13px]"
                >
                  {fieldErrors.name}
                </p>
              )}
            </div>

            <div className="space-y-2">
              <label
                htmlFor="service-description"
                className="block font-label-md text-label-md text-on-surface font-semibold"
              >
                Description (facultative)
              </label>
              <textarea
                id="service-description"
                name="description"
                rows={3}
                maxLength={255}
                value={description}
                onChange={(e) => {
                  setDescription(e.target.value);
                  if (fieldErrors.description) {
                    setFieldErrors((prev) => ({
                      ...prev,
                      description: undefined,
                    }));
                  }
                }}
                aria-invalid={Boolean(fieldErrors.description)}
                aria-describedby={
                  fieldErrors.description
                    ? 'service-description-error'
                    : undefined
                }
                placeholder="Courte description du service (255 caractères max.)"
                className="w-full p-4 rounded-xl bg-surface-container-low text-on-surface font-body-md text-body-md focus:bg-surface-container-lowest focus:outline-none focus:ring-2 focus:ring-secondary/40"
              />
              {fieldErrors.description && (
                <p
                  id="service-description-error"
                  role="alert"
                  className="text-error font-body-md text-[13px]"
                >
                  {fieldErrors.description}
                </p>
              )}
            </div>

            <div className="space-y-2">
              <label
                htmlFor="service-timezone"
                className="block font-label-md text-label-md text-on-surface font-semibold"
              >
                Fuseau horaire
              </label>
              <select
                id="service-timezone"
                name="timezone"
                value={timezone}
                onChange={(e) => {
                  setTimezone(e.target.value);
                  if (fieldErrors.timezone) {
                    setFieldErrors((prev) => ({
                      ...prev,
                      timezone: undefined,
                    }));
                  }
                }}
                aria-invalid={Boolean(fieldErrors.timezone)}
                aria-describedby={
                  fieldErrors.timezone ? 'service-timezone-error' : undefined
                }
                className="w-full h-12 px-4 rounded-xl bg-surface-container-low text-on-surface font-body-md text-body-md focus:bg-surface-container-lowest focus:outline-none focus:ring-2 focus:ring-secondary/40"
              >
                {timezoneOptions.map((tz) => (
                  <option key={tz} value={tz}>
                    {tz}
                  </option>
                ))}
              </select>
              {fieldErrors.timezone && (
                <p
                  id="service-timezone-error"
                  role="alert"
                  className="text-error font-body-md text-[13px]"
                >
                  {fieldErrors.timezone}
                </p>
              )}
            </div>

            {isEdit && (
              <div className="flex items-center gap-3 pt-1">
                <input
                  id="service-active"
                  name="active"
                  type="checkbox"
                  checked={active}
                  onChange={(e) => setActive(e.target.checked)}
                  className="w-5 h-5 rounded accent-primary cursor-pointer"
                />
                <label
                  htmlFor="service-active"
                  className="font-label-md text-label-md text-on-surface font-semibold cursor-pointer"
                >
                  Service actif (visible sur le portail public)
                </label>
              </div>
            )}

            <div className="pt-2 flex flex-col-reverse sm:flex-row sm:justify-end gap-3">
              <Link
                to="/admin/services"
                className="h-11 px-5 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md inline-flex items-center justify-center transition-colors"
              >
                Annuler
              </Link>
              <button
                type="submit"
                disabled={submitting || !hasChanges}
                className="h-11 px-6 rounded-xl bg-primary hover:bg-secondary disabled:opacity-60 disabled:cursor-not-allowed text-on-primary font-label-md text-label-md inline-flex items-center justify-center gap-2 transition-colors cursor-pointer"
              >
                {submitting ? (
                  <>
                    <span className="material-symbols-outlined text-[18px] animate-spin">
                      progress_activity
                    </span>
                    <span>Enregistrement...</span>
                  </>
                ) : (
                  <>
                    <span className="material-symbols-outlined text-[18px]">
                      save
                    </span>
                    <span>
                      {isEdit ? 'Enregistrer les modifications' : 'Créer le service'}
                    </span>
                  </>
                )}
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
};
