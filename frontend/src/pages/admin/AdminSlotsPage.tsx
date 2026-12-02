import React, { useCallback, useEffect, useState } from 'react';
import {
  Link,
  useLocation,
  useParams,
  useSearchParams,
} from 'react-router-dom';
import { ConfirmDialog } from '../../components/ConfirmDialog';
import {
  fetchAdminServiceById,
  fetchAdminServiceSlots,
  isApiError,
  updateAdminSlot,
} from '../../services/api';
import { AdminServiceResponse, AdminSlotResponse } from '../../types/api';
import {
  formatFrenchFullDate,
  getTodayIsoDate,
  isValidIsoDate,
} from '../../utils/dateUtils';

interface SlotsLocationState {
  successMessage?: string;
}

function formatSlotMutationConflict(
  err: unknown,
  action: 'deactivate' | 'activate',
  fallback: string
): string {
  if (!isApiError(err)) {
    return fallback;
  }
  if (err.status === 409) {
    if (err.code === 'RESOURCE_CONFLICT') {
      return action === 'deactivate'
        ? 'Impossible de désactiver ce créneau car il possède une réservation confirmée.'
        : 'Conflit : un créneau actif commence déjà à cette heure.';
    }
    if (err.code === 'SLOT_OVERLAP') {
      return 'Impossible de réactiver ce créneau : il chevauche un créneau actif pour ce service.';
    }
    if (err.code === 'SLOT_IN_PAST') {
      return 'Impossible de réactiver ce créneau : il est déjà passé.';
    }
  }
  return err.userMessage;
}

function renderSlotStatusBadge(slot: AdminSlotResponse): React.ReactNode {
  if (!slot.active) {
    return (
      <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-surface-container-high text-on-surface-variant font-label-sm text-label-sm font-semibold">
        <span className="material-symbols-outlined text-[14px]">
          pause_circle
        </span>
        <span>
          {slot.bookingStatus === 'CANCELLED_HISTORY'
            ? 'Désactivé (annulation antérieure)'
            : 'Désactivé'}
        </span>
      </span>
    );
  }

  if (slot.bookingStatus === 'CONFIRMED') {
    return (
      <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-secondary-fixed text-on-secondary-fixed font-label-sm text-label-sm font-semibold">
        <span className="material-symbols-outlined text-[14px]">
          event_busy
        </span>
        <span>Actif et réservé</span>
      </span>
    );
  }

  return (
    <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-tertiary-fixed text-on-tertiary-fixed font-label-sm text-label-sm font-semibold">
      <span className="material-symbols-outlined text-[14px]">
        check_circle
      </span>
      <span>
        {slot.bookingStatus === 'CANCELLED_HISTORY'
          ? 'Actif et libre (annulation antérieure)'
          : 'Actif et libre'}
      </span>
    </span>
  );
}

export const AdminSlotsPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const [searchParams, setSearchParams] = useSearchParams();
  const location = useLocation();
  const locationState = location.state as SlotsLocationState | null;

  const serviceId = id ? Number(id) : NaN;
  const queryDate = searchParams.get('date');

  const [service, setService] = useState<AdminServiceResponse | null>(null);
  const [selectedDate, setSelectedDate] = useState<string>(() =>
    queryDate && isValidIsoDate(queryDate) ? queryDate : ''
  );
  const [slots, setSlots] = useState<AdminSlotResponse[]>([]);

  const [loadingService, setLoadingService] = useState(true);
  const [loadingSlots, setLoadingSlots] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(
    locationState?.successMessage ?? null
  );
  const [actionError, setActionError] = useState<string | null>(null);

  const [pendingSlotId, setPendingSlotId] = useState<number | null>(null);
  const [slotToDeactivate, setSlotToDeactivate] =
    useState<AdminSlotResponse | null>(null);
  const [dialogError, setDialogError] = useState<string | null>(null);

  const loadService = useCallback(async () => {
    if (!Number.isInteger(serviceId) || serviceId <= 0) {
      setError('Identifiant de service invalide.');
      setLoadingService(false);
      return;
    }

    setLoadingService(true);
    setError(null);
    try {
      const svc = await fetchAdminServiceById(serviceId);
      setService(svc);
      setSelectedDate((prev) => {
        if (prev && isValidIsoDate(prev)) {
          return prev;
        }
        return getTodayIsoDate(svc.timezone);
      });
    } catch (err) {
      setError(
        isApiError(err)
          ? err.userMessage
          : 'Impossible de charger les détails du service.'
      );
    } finally {
      setLoadingService(false);
    }
  }, [serviceId]);

  useEffect(() => {
    void loadService();
  }, [loadService]);

  const loadSlots = useCallback(async () => {
    if (
      !service ||
      !selectedDate ||
      !isValidIsoDate(selectedDate) ||
      !Number.isInteger(serviceId) ||
      serviceId <= 0
    ) {
      return;
    }

    setLoadingSlots(true);
    setError(null);
    try {
      const data = await fetchAdminServiceSlots(serviceId, selectedDate);
      setSlots(data);
    } catch (err) {
      setError(
        isApiError(err)
          ? err.userMessage
          : 'Impossible de charger les créneaux du service.'
      );
    } finally {
      setLoadingSlots(false);
    }
  }, [service, selectedDate, serviceId]);

  useEffect(() => {
    void loadSlots();
  }, [loadSlots]);

  const handleDateChange = (nextDate: string) => {
    setSelectedDate(nextDate);
    setActionError(null);
    if (isValidIsoDate(nextDate)) {
      setSearchParams({ date: nextDate }, { replace: true });
    }
  };

  const handleConfirmDeactivate = async () => {
    if (!slotToDeactivate || pendingSlotId !== null) {
      return;
    }
    setPendingSlotId(slotToDeactivate.id);
    setDialogError(null);
    setActionError(null);

    try {
      const updated = await updateAdminSlot(slotToDeactivate.id, {
        active: false,
      });
      setSlots((prev) =>
        prev.map((item) => (item.id === updated.id ? updated : item))
      );
      setNotice(
        `Le créneau ${updated.startTime} - ${updated.endTime} a été désactivé.`
      );
      setSlotToDeactivate(null);
    } catch (err) {
      setDialogError(
        formatSlotMutationConflict(
          err,
          'deactivate',
          'Impossible de désactiver ce créneau.'
        )
      );
    } finally {
      setPendingSlotId(null);
    }
  };

  const handleActivate = async (slot: AdminSlotResponse) => {
    if (pendingSlotId !== null) {
      return;
    }
    setPendingSlotId(slot.id);
    setActionError(null);

    try {
      const updated = await updateAdminSlot(slot.id, { active: true });
      setSlots((prev) =>
        prev.map((item) => (item.id === updated.id ? updated : item))
      );
      setNotice(
        `Le créneau ${updated.startTime} - ${updated.endTime} a été réactivé.`
      );
    } catch (err) {
      setActionError(
        formatSlotMutationConflict(
          err,
          'activate',
          'Impossible de réactiver ce créneau.'
        )
      );
    } finally {
      setPendingSlotId(null);
    }
  };

  const isLoading = loadingService || loadingSlots;

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="space-y-1">
          <Link
            to="/admin/services"
            className="inline-flex items-center gap-1.5 font-label-md text-label-md text-secondary hover:underline"
          >
            <span className="material-symbols-outlined text-[18px]">
              arrow_back
            </span>
            <span>Retour aux services</span>
          </Link>
          <div className="flex flex-wrap items-center gap-3">
            <h1 className="font-headline-md text-headline-md text-primary font-bold">
              {service ? `Créneaux — ${service.name}` : 'Gestion des créneaux'}
            </h1>
            {service && !service.active && (
              <span className="px-3 py-1 rounded-full bg-surface-container-high text-on-surface-variant font-label-sm text-label-sm font-semibold">
                Service inactif
              </span>
            )}
          </div>
          {service && (
            <p className="font-body-md text-body-md text-on-surface-variant">
              Fuseau horaire : {service.timezone} — Tous les créneaux (libres,
              réservés et désactivés) sont affichés.
            </p>
          )}
        </div>

        {service && (
          <Link
            to={`/admin/slots/new?serviceId=${service.id}${
              isValidIsoDate(selectedDate) ? `&date=${selectedDate}` : ''
            }`}
            className="inline-flex items-center justify-center gap-2 h-11 px-5 rounded-xl bg-primary hover:bg-secondary text-on-primary font-label-md text-label-md transition-colors shrink-0"
          >
            <span className="material-symbols-outlined text-[18px]">
              more_time
            </span>
            <span>Ajouter un créneau</span>
          </Link>
        )}
      </div>

      {service && (
        <div className="bg-surface-container-lowest rounded-2xl p-5 shadow-sm flex flex-col sm:flex-row sm:items-end justify-between gap-4">
          <div className="space-y-1.5">
            <label
              htmlFor="admin-slots-date"
              className="block font-label-md text-label-md text-on-surface font-semibold"
            >
              Date
            </label>
            <input
              id="admin-slots-date"
              type="date"
              value={selectedDate}
              onChange={(e) => handleDateChange(e.target.value)}
              className="h-11 px-4 rounded-xl bg-surface-container-low text-on-surface font-body-md text-body-md focus:bg-surface-container-lowest focus:outline-none focus:ring-2 focus:ring-secondary/40"
            />
          </div>
          {isValidIsoDate(selectedDate) && (
            <p className="font-body-md text-body-md text-on-surface-variant">
              Affichage pour le{' '}
              <span className="font-semibold text-primary">
                {formatFrenchFullDate(selectedDate)}
              </span>
            </p>
          )}
        </div>
      )}

      {notice && (
        <div
          role="status"
          aria-live="polite"
          className="p-4 rounded-xl bg-tertiary-fixed text-on-tertiary-fixed font-body-md text-body-md flex items-center justify-between gap-3"
        >
          <div className="flex items-center gap-2.5">
            <span className="material-symbols-outlined text-[20px]">
              check_circle
            </span>
            <span>{notice}</span>
          </div>
          <button
            type="button"
            onClick={() => setNotice(null)}
            className="text-on-tertiary-fixed/80 hover:text-on-tertiary-fixed font-label-sm text-label-sm cursor-pointer"
          >
            Fermer
          </button>
        </div>
      )}

      {actionError && (
        <div
          role="alert"
          className="p-4 rounded-xl bg-error-container text-on-error-container font-body-md text-body-md flex items-center gap-2.5"
        >
          <span className="material-symbols-outlined text-[20px]">error</span>
          <span>{actionError}</span>
        </div>
      )}

      {isLoading && (
        <div
          role="status"
          aria-live="polite"
          className="bg-surface-container-lowest rounded-2xl p-10 text-center shadow-sm text-on-surface-variant font-body-md"
        >
          Chargement des créneaux...
        </div>
      )}

      {!isLoading && error && (
        <div
          role="alert"
          className="bg-error-container text-on-error-container rounded-2xl p-6 flex flex-col sm:flex-row sm:items-center justify-between gap-4"
        >
          <div className="flex items-center gap-3">
            <span className="material-symbols-outlined text-[24px]">error</span>
            <p className="font-body-md text-body-md font-medium">{error}</p>
          </div>
          <button
            type="button"
            onClick={() => void (service ? loadSlots() : loadService())}
            className="h-10 px-5 rounded-xl bg-primary text-on-primary hover:bg-secondary font-label-md text-label-md transition-colors cursor-pointer shrink-0"
          >
            Réessayer
          </button>
        </div>
      )}

      {!isLoading && !error && service && slots.length === 0 && (
        <div className="bg-surface-container-lowest rounded-2xl p-10 text-center shadow-sm space-y-4">
          <span className="material-symbols-outlined text-[36px] text-outline">
            event_busy
          </span>
          <div className="space-y-1">
            <h2 className="font-title-md text-title-md text-primary font-semibold">
              Aucun créneau pour cette date
            </h2>
            <p className="font-body-md text-body-md text-on-surface-variant">
              Changez de date ou ajoutez un nouveau créneau pour ce service.
            </p>
          </div>
          <div>
            <Link
              to={`/admin/slots/new?serviceId=${service.id}&date=${selectedDate}`}
              className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-primary hover:bg-secondary text-on-primary font-label-md text-label-md transition-colors"
            >
              <span className="material-symbols-outlined text-[18px]">
                more_time
              </span>
              <span>Ajouter un créneau</span>
            </Link>
          </div>
        </div>
      )}

      {!isLoading && !error && slots.length > 0 && (
        <div className="bg-surface-container-lowest rounded-2xl shadow-sm overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-surface-container-high bg-surface-container-low/60 font-label-md text-label-md text-on-surface-variant">
                  <th className="py-3.5 px-5 font-semibold">Date</th>
                  <th className="py-3.5 px-5 font-semibold">Début</th>
                  <th className="py-3.5 px-5 font-semibold">Fin</th>
                  <th className="py-3.5 px-5 font-semibold">Statut</th>
                  <th className="py-3.5 px-5 font-semibold text-right">
                    Actions
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-surface-container-high font-body-md text-body-md">
                {slots.map((slot) => {
                  const isBusy = pendingSlotId === slot.id;
                  const isConfirmed = slot.bookingStatus === 'CONFIRMED';

                  return (
                    <tr
                      key={slot.id}
                      className="hover:bg-surface-container-low/40 transition-colors"
                    >
                      <td className="py-4 px-5 text-on-surface whitespace-nowrap">
                        {formatFrenchFullDate(slot.date)}
                      </td>
                      <td className="py-4 px-5 font-semibold text-primary whitespace-nowrap">
                        {slot.startTime}
                      </td>
                      <td className="py-4 px-5 font-semibold text-primary whitespace-nowrap">
                        {slot.endTime}
                      </td>
                      <td className="py-4 px-5 whitespace-nowrap">
                        {renderSlotStatusBadge(slot)}
                      </td>
                      <td className="py-4 px-5 text-right whitespace-nowrap">
                        <div className="inline-flex items-center justify-end gap-2">
                          <Link
                            to={`/admin/slots/${slot.id}/edit`}
                            className="inline-flex items-center gap-1.5 h-9 px-3 rounded-lg bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md transition-colors"
                          >
                            <span className="material-symbols-outlined text-[16px]">
                              edit
                            </span>
                            <span>Modifier</span>
                          </Link>

                          {slot.active ? (
                            <button
                              type="button"
                              disabled={isBusy || isConfirmed}
                              title={
                                isConfirmed
                                  ? 'Désactivation impossible : ce créneau possède une réservation confirmée.'
                                  : undefined
                              }
                              onClick={() => {
                                setDialogError(null);
                                setSlotToDeactivate(slot);
                              }}
                              className="inline-flex items-center gap-1.5 h-9 px-3 rounded-lg bg-error-container hover:opacity-90 disabled:opacity-50 disabled:cursor-not-allowed text-on-error-container font-label-md text-label-md transition-opacity cursor-pointer"
                            >
                              <span className="material-symbols-outlined text-[16px]">
                                block
                              </span>
                              <span>Désactiver</span>
                            </button>
                          ) : (
                            <button
                              type="button"
                              disabled={isBusy}
                              onClick={() => void handleActivate(slot)}
                              className="inline-flex items-center gap-1.5 h-9 px-3 rounded-lg bg-tertiary-fixed hover:opacity-90 disabled:opacity-60 text-on-tertiary-fixed font-label-md text-label-md transition-opacity cursor-pointer"
                            >
                              <span className="material-symbols-outlined text-[16px]">
                                check_circle
                              </span>
                              <span>
                                {isBusy ? 'Activation...' : 'Réactiver'}
                              </span>
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}

      <ConfirmDialog
        isOpen={Boolean(slotToDeactivate)}
        title="Désactiver ce créneau ?"
        message={
          slotToDeactivate
            ? `Le créneau du ${formatFrenchFullDate(slotToDeactivate.date)} (${slotToDeactivate.startTime} - ${slotToDeactivate.endTime}) ne pourra plus être réservé.`
            : ''
        }
        confirmLabel="Confirmer la désactivation"
        busy={pendingSlotId !== null}
        error={dialogError}
        onConfirm={() => void handleConfirmDeactivate()}
        onCancel={() => {
          if (pendingSlotId === null) {
            setSlotToDeactivate(null);
            setDialogError(null);
          }
        }}
      />
    </div>
  );
};
