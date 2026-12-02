import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Link,
  useNavigate,
  useParams,
  useSearchParams,
} from 'react-router-dom';
import {
  createAdminSlot,
  fetchAdminServices,
  fetchAdminSlotById,
  isApiError,
  updateAdminSlot,
} from '../../services/api';
import {
  AdminServiceResponse,
  AdminSlotBookingStatus,
  SlotPatchRequest,
} from '../../types/api';
import { getTodayIsoDate, isValidIsoDate } from '../../utils/dateUtils';

const TIME_PATTERN = /^([01][0-9]|2[0-3]):[0-5][0-9]$/;

interface SlotFormErrors {
  serviceId?: string;
  date?: string;
  startTime?: string;
  endTime?: string;
}

interface OriginalSlotSnapshot {
  date: string;
  startTime: string;
  endTime: string;
  active: boolean;
  bookingStatus: AdminSlotBookingStatus;
}

function normalizeTime(value: string): string {
  return value.trim().slice(0, 5);
}

export const AdminSlotFormPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();

  const isEdit = Boolean(id);
  const slotId = id ? Number(id) : NaN;
  const queryServiceId = searchParams.get('serviceId');
  const queryDate = searchParams.get('date');

  const [services, setServices] = useState<AdminServiceResponse[]>([]);
  const [originalSlot, setOriginalSlot] =
    useState<OriginalSlotSnapshot | null>(null);

  const [serviceId, setServiceId] = useState<string>('');
  const [date, setDate] = useState<string>('');
  const [startTime, setStartTime] = useState<string>('');
  const [endTime, setEndTime] = useState<string>('');
  const [active, setActive] = useState<boolean>(true);

  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<SlotFormErrors>({});
  const [formError, setFormError] = useState<string | null>(null);

  const loadInitialData = useCallback(async () => {
    if (isEdit && (!Number.isInteger(slotId) || slotId <= 0)) {
      setLoadError('Identifiant de créneau invalide.');
      setLoading(false);
      return;
    }

    setLoading(true);
    setLoadError(null);

    try {
      const [allServices, existingSlot] = await Promise.all([
        fetchAdminServices(),
        isEdit ? fetchAdminSlotById(slotId) : Promise.resolve(null),
      ]);

      setServices(allServices);

      if (existingSlot) {
        setServiceId(String(existingSlot.serviceId));
        setDate(existingSlot.date);
        setStartTime(normalizeTime(existingSlot.startTime));
        setEndTime(normalizeTime(existingSlot.endTime));
        setActive(existingSlot.active);
        setOriginalSlot({
          date: existingSlot.date,
          startTime: normalizeTime(existingSlot.startTime),
          endTime: normalizeTime(existingSlot.endTime),
          active: existingSlot.active,
          bookingStatus: existingSlot.bookingStatus,
        });
      } else {
        const parsedQueryServiceId = queryServiceId
          ? Number(queryServiceId)
          : NaN;
        const matchedService =
          allServices.find((s) => s.id === parsedQueryServiceId) ??
          allServices.find((s) => s.active) ??
          allServices[0];

        if (matchedService) {
          setServiceId(String(matchedService.id));
          setDate(
            queryDate && isValidIsoDate(queryDate)
              ? queryDate
              : getTodayIsoDate(matchedService.timezone)
          );
        } else {
          setServiceId('');
          setDate(
            queryDate && isValidIsoDate(queryDate)
              ? queryDate
              : getTodayIsoDate()
          );
        }
      }
    } catch (err) {
      setLoadError(
        isApiError(err)
          ? err.userMessage
          : 'Impossible de charger les données du créneau.'
      );
    } finally {
      setLoading(false);
    }
  }, [isEdit, slotId, queryServiceId, queryDate]);

  useEffect(() => {
    void loadInitialData();
  }, [loadInitialData]);

  const selectedService = services.find(
    (s) => s.id === Number(serviceId)
  );
  const serviceTimezone = selectedService?.timezone ?? 'Africa/Casablanca';
  const isConfirmedLocked =
    isEdit && originalSlot?.bookingStatus === 'CONFIRMED';

  const slotPatchPayload = useMemo<SlotPatchRequest>(() => {
    if (!originalSlot) {
      return {};
    }
    const patch: SlotPatchRequest = {};
    const normalizedStart = normalizeTime(startTime);
    const normalizedEnd = normalizeTime(endTime);

    if (date !== originalSlot.date) {
      patch.date = date;
    }
    if (normalizedStart !== originalSlot.startTime) {
      patch.startTime = normalizedStart;
    }
    if (normalizedEnd !== originalSlot.endTime) {
      patch.endTime = normalizedEnd;
    }
    if (active !== originalSlot.active) {
      patch.active = active;
    }
    return patch;
  }, [originalSlot, date, startTime, endTime, active]);

  const hasChanges = !isEdit || Object.keys(slotPatchPayload).length > 0;

  const validate = (): SlotFormErrors => {
    const errors: SlotFormErrors = {};
    const parsedServiceId = Number(serviceId);
    const normalizedStart = normalizeTime(startTime);
    const normalizedEnd = normalizeTime(endTime);

    if (!isEdit && (!Number.isInteger(parsedServiceId) || parsedServiceId <= 0)) {
      errors.serviceId = 'Veuillez sélectionner un service.';
    }

    const scheduleChanged =
      !isEdit ||
      !originalSlot ||
      date !== originalSlot.date ||
      normalizedStart !== originalSlot.startTime ||
      normalizedEnd !== originalSlot.endTime;

    if (!isValidIsoDate(date)) {
      errors.date = 'Veuillez saisir une date valide.';
    } else if (scheduleChanged && date < getTodayIsoDate(serviceTimezone)) {
      errors.date = 'La date du créneau ne peut pas être dans le passé.';
    }

    if (!TIME_PATTERN.test(normalizedStart)) {
      errors.startTime = 'Veuillez saisir une heure de début valide (HH:mm).';
    }

    if (!TIME_PATTERN.test(normalizedEnd)) {
      errors.endTime = 'Veuillez saisir une heure de fin valide (HH:mm).';
    } else if (
      TIME_PATTERN.test(normalizedStart) &&
      normalizedEnd <= normalizedStart
    ) {
      errors.endTime =
        'L’heure de fin doit être postérieure à l’heure de début.';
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
      validationErrors.serviceId ||
      validationErrors.date ||
      validationErrors.startTime ||
      validationErrors.endTime
    ) {
      setFieldErrors(validationErrors);
      return;
    }

    setFieldErrors({});
    if (isEdit && Object.keys(slotPatchPayload).length === 0) {
      return;
    }
    setSubmitting(true);

    const parsedServiceId = Number(serviceId);
    const normalizedStart = normalizeTime(startTime);
    const normalizedEnd = normalizeTime(endTime);

    try {
      if (isEdit) {
        const updated = await updateAdminSlot(slotId, slotPatchPayload);
        navigate(
          `/admin/services/${updated.serviceId}/slots?date=${updated.date}`,
          {
            replace: true,
            state: {
              successMessage: `Le créneau ${updated.startTime} - ${updated.endTime} a été mis à jour.`,
            },
          }
        );
      } else {
        const created = await createAdminSlot({
          serviceId: parsedServiceId,
          date,
          startTime: normalizedStart,
          endTime: normalizedEnd,
        });
        navigate(
          `/admin/services/${created.serviceId}/slots?date=${created.date}`,
          {
            replace: true,
            state: {
              successMessage: `Le créneau ${created.startTime} - ${created.endTime} a été créé.`,
            },
          }
        );
      }
    } catch (err) {
      if (isApiError(err)) {
        if (err.status === 409) {
          if (err.code === 'SLOT_OVERLAP') {
            setFormError(
              'Ce créneau chevauche un créneau actif existant pour ce service.'
            );
          } else if (err.code === 'SLOT_IN_PAST') {
            setFormError(
              'Ce créneau est déjà passé. Veuillez choisir une date et une heure futures.'
            );
          } else if (err.code === 'RESOURCE_CONFLICT') {
            setFormError(
              isEdit
                ? 'Impossible de modifier ce créneau : il possède déjà une réservation confirmée ou un autre créneau actif commence à cette heure.'
                : 'Conflit : un créneau actif commence déjà à cette heure ou le service sélectionné est désactivé.'
            );
          } else {
            setFormError(err.userMessage);
          }
        } else if (err.status === 400 && err.errors.length > 0) {
          const nextFieldErrors: SlotFormErrors = {};
          const unmapped: string[] = [];
          for (const item of err.errors) {
            if (item.field === 'serviceId') {
              nextFieldErrors.serviceId = item.message;
            } else if (item.field === 'date') {
              nextFieldErrors.date = item.message;
            } else if (item.field === 'startTime') {
              nextFieldErrors.startTime = item.message;
            } else if (item.field === 'endTime') {
              nextFieldErrors.endTime = item.message;
            } else {
              unmapped.push(item.message);
            }
          }
          setFieldErrors(nextFieldErrors);
          if (unmapped.length > 0) {
            setFormError(unmapped.join(' '));
          } else if (
            !nextFieldErrors.serviceId &&
            !nextFieldErrors.date &&
            !nextFieldErrors.startTime &&
            !nextFieldErrors.endTime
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

  const backHref =
    selectedService && isValidIsoDate(date)
      ? `/admin/services/${selectedService.id}/slots?date=${date}`
      : selectedService
        ? `/admin/services/${selectedService.id}/slots`
        : '/admin/services';

  return (
    <div className="max-w-[760px] space-y-6">
      <div className="flex items-center justify-between gap-4">
        <div>
          <h1 className="font-headline-md text-headline-md text-primary font-bold">
            {isEdit ? 'Modifier un créneau' : 'Créer un créneau'}
          </h1>
          <p className="font-body-md text-body-md text-on-surface-variant mt-1">
            {isEdit
              ? 'Modifiez la date, les horaires ou le statut du créneau.'
              : 'Définissez un créneau horaire pour un service actif.'}
          </p>
        </div>

        <Link
          to={backHref}
          className="inline-flex items-center gap-2 h-10 px-4 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md transition-colors shrink-0"
        >
          <span className="material-symbols-outlined text-[18px]">
            arrow_back
          </span>
          <span>Retour</span>
        </Link>
      </div>

      {loading && (
        <div
          role="status"
          aria-live="polite"
          className="bg-surface-container-lowest rounded-2xl p-10 text-center shadow-sm text-on-surface-variant font-body-md"
        >
          Chargement du formulaire...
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
            onClick={() => void loadInitialData()}
            className="h-10 px-5 rounded-xl bg-primary text-on-primary hover:bg-secondary font-label-md text-label-md transition-colors cursor-pointer shrink-0"
          >
            Réessayer
          </button>
        </div>
      )}

      {!loading && !loadError && !isEdit && services.length === 0 && (
        <div className="bg-surface-container-lowest rounded-2xl p-8 text-center shadow-sm space-y-4">
          <h2 className="font-title-md text-title-md text-primary font-semibold">
            Aucun service disponible
          </h2>
          <p className="font-body-md text-body-md text-on-surface-variant">
            Créez d&apos;abord un service avant d&apos;ouvrir un créneau.
          </p>
          <Link
            to="/admin/services/new"
            className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-primary hover:bg-secondary text-on-primary font-label-md text-label-md transition-colors"
          >
            <span>Créer un service</span>
          </Link>
        </div>
      )}

      {!loading && !loadError && (isEdit || services.length > 0) && (
        <div className="bg-surface-container-lowest rounded-2xl p-6 sm:p-8 shadow-sm space-y-6">
          {isConfirmedLocked && (
            <div
              role="status"
              className="p-4 rounded-xl bg-surface-container text-on-surface font-body-md text-body-md flex items-start gap-2.5"
            >
              <span className="material-symbols-outlined text-[20px] text-secondary shrink-0 mt-0.5">
                lock
              </span>
              <span>
                Ce créneau possède une réservation confirmée : la date, les
                horaires et la désactivation sont verrouillés.
              </span>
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
                htmlFor="slot-service"
                className="block font-label-md text-label-md text-on-surface font-semibold"
              >
                Service
              </label>
              {isEdit ? (
                <input
                  id="slot-service"
                  type="text"
                  readOnly
                  value={
                    selectedService
                      ? `${selectedService.name} (${selectedService.timezone})`
                      : `Service #${serviceId}`
                  }
                  className="w-full h-12 px-4 rounded-xl bg-surface-container-low/70 text-on-surface-variant font-body-md text-body-md"
                />
              ) : (
                <select
                  id="slot-service"
                  name="serviceId"
                  value={serviceId}
                  onChange={(e) => {
                    setServiceId(e.target.value);
                    if (fieldErrors.serviceId) {
                      setFieldErrors((prev) => ({
                        ...prev,
                        serviceId: undefined,
                      }));
                    }
                  }}
                  aria-invalid={Boolean(fieldErrors.serviceId)}
                  aria-describedby={
                    fieldErrors.serviceId ? 'slot-service-error' : undefined
                  }
                  className="w-full h-12 px-4 rounded-xl bg-surface-container-low text-on-surface font-body-md text-body-md focus:bg-surface-container-lowest focus:outline-none focus:ring-2 focus:ring-secondary/40"
                >
                  {services.map((svc) => (
                    <option key={svc.id} value={String(svc.id)}>
                      {svc.active ? svc.name : `${svc.name} (inactif)`}
                    </option>
                  ))}
                </select>
              )}
              {fieldErrors.serviceId && (
                <p
                  id="slot-service-error"
                  role="alert"
                  className="text-error font-body-md text-[13px]"
                >
                  {fieldErrors.serviceId}
                </p>
              )}
            </div>

            <div className="space-y-2">
              <label
                htmlFor="slot-date"
                className="block font-label-md text-label-md text-on-surface font-semibold"
              >
                Date ({serviceTimezone})
              </label>
              <input
                id="slot-date"
                name="date"
                type="date"
                disabled={isConfirmedLocked}
                value={date}
                onChange={(e) => {
                  setDate(e.target.value);
                  if (fieldErrors.date) {
                    setFieldErrors((prev) => ({ ...prev, date: undefined }));
                  }
                }}
                aria-invalid={Boolean(fieldErrors.date)}
                aria-describedby={
                  fieldErrors.date ? 'slot-date-error' : undefined
                }
                className="w-full h-12 px-4 rounded-xl bg-surface-container-low disabled:opacity-60 disabled:cursor-not-allowed text-on-surface font-body-md text-body-md focus:bg-surface-container-lowest focus:outline-none focus:ring-2 focus:ring-secondary/40"
                required
              />
              {fieldErrors.date && (
                <p
                  id="slot-date-error"
                  role="alert"
                  className="text-error font-body-md text-[13px]"
                >
                  {fieldErrors.date}
                </p>
              )}
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div className="space-y-2">
                <label
                  htmlFor="slot-start-time"
                  className="block font-label-md text-label-md text-on-surface font-semibold"
                >
                  Heure de début
                </label>
                <input
                  id="slot-start-time"
                  name="startTime"
                  type="time"
                  disabled={isConfirmedLocked}
                  value={startTime}
                  onChange={(e) => {
                    setStartTime(e.target.value);
                    if (fieldErrors.startTime) {
                      setFieldErrors((prev) => ({
                        ...prev,
                        startTime: undefined,
                      }));
                    }
                  }}
                  aria-invalid={Boolean(fieldErrors.startTime)}
                  aria-describedby={
                    fieldErrors.startTime ? 'slot-start-time-error' : undefined
                  }
                  className="w-full h-12 px-4 rounded-xl bg-surface-container-low disabled:opacity-60 disabled:cursor-not-allowed text-on-surface font-body-md text-body-md focus:bg-surface-container-lowest focus:outline-none focus:ring-2 focus:ring-secondary/40"
                  required
                />
                {fieldErrors.startTime && (
                  <p
                    id="slot-start-time-error"
                    role="alert"
                    className="text-error font-body-md text-[13px]"
                  >
                    {fieldErrors.startTime}
                  </p>
                )}
              </div>

              <div className="space-y-2">
                <label
                  htmlFor="slot-end-time"
                  className="block font-label-md text-label-md text-on-surface font-semibold"
                >
                  Heure de fin
                </label>
                <input
                  id="slot-end-time"
                  name="endTime"
                  type="time"
                  disabled={isConfirmedLocked}
                  value={endTime}
                  onChange={(e) => {
                    setEndTime(e.target.value);
                    if (fieldErrors.endTime) {
                      setFieldErrors((prev) => ({
                        ...prev,
                        endTime: undefined,
                      }));
                    }
                  }}
                  aria-invalid={Boolean(fieldErrors.endTime)}
                  aria-describedby={
                    fieldErrors.endTime ? 'slot-end-time-error' : undefined
                  }
                  className="w-full h-12 px-4 rounded-xl bg-surface-container-low disabled:opacity-60 disabled:cursor-not-allowed text-on-surface font-body-md text-body-md focus:bg-surface-container-lowest focus:outline-none focus:ring-2 focus:ring-secondary/40"
                  required
                />
                {fieldErrors.endTime && (
                  <p
                    id="slot-end-time-error"
                    role="alert"
                    className="text-error font-body-md text-[13px]"
                  >
                    {fieldErrors.endTime}
                  </p>
                )}
              </div>
            </div>

            {isEdit && (
              <div className="flex items-center gap-3 pt-1">
                <input
                  id="slot-active"
                  name="active"
                  type="checkbox"
                  disabled={Boolean(isConfirmedLocked && originalSlot?.active)}
                  checked={active}
                  onChange={(e) => setActive(e.target.checked)}
                  className="w-5 h-5 rounded accent-primary cursor-pointer disabled:opacity-60 disabled:cursor-not-allowed"
                />
                <label
                  htmlFor="slot-active"
                  className="font-label-md text-label-md text-on-surface font-semibold cursor-pointer"
                >
                  Créneau actif (proposé à la réservation)
                </label>
              </div>
            )}

            <div className="pt-2 flex flex-col-reverse sm:flex-row sm:justify-end gap-3">
              <Link
                to={backHref}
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
                      {isEdit ? 'Enregistrer les modifications' : 'Créer le créneau'}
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
