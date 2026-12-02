import React, { useCallback, useEffect, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { ConfirmDialog } from '../../components/ConfirmDialog';
import {
  fetchAdminServices,
  isApiError,
  updateAdminService,
} from '../../services/api';
import { AdminServiceResponse } from '../../types/api';

interface ServicesLocationState {
  successMessage?: string;
}

export const AdminServicesPage: React.FC = () => {
  const location = useLocation();
  const locationState = location.state as ServicesLocationState | null;

  const [services, setServices] = useState<AdminServiceResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(
    locationState?.successMessage ?? null
  );
  const [actionError, setActionError] = useState<string | null>(null);

  const [pendingToggleId, setPendingToggleId] = useState<number | null>(null);
  const [serviceToDeactivate, setServiceToDeactivate] =
    useState<AdminServiceResponse | null>(null);
  const [dialogError, setDialogError] = useState<string | null>(null);

  const loadServices = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchAdminServices();
      setServices(data);
    } catch (err) {
      setError(
        isApiError(err)
          ? err.userMessage
          : 'Impossible de charger la liste des services.'
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadServices();
  }, [loadServices]);

  const handleConfirmDeactivate = async () => {
    if (!serviceToDeactivate || pendingToggleId !== null) {
      return;
    }
    setPendingToggleId(serviceToDeactivate.id);
    setDialogError(null);
    setActionError(null);
    try {
      const updated = await updateAdminService(serviceToDeactivate.id, {
        active: false,
      });
      setServices((prev) =>
        prev.map((item) => (item.id === updated.id ? updated : item))
      );
      setNotice(`Le service « ${updated.name} » a été désactivé.`);
      setServiceToDeactivate(null);
    } catch (err) {
      setDialogError(
        isApiError(err)
          ? err.userMessage
          : 'Impossible de désactiver ce service.'
      );
    } finally {
      setPendingToggleId(null);
    }
  };

  const handleActivate = async (service: AdminServiceResponse) => {
    if (pendingToggleId !== null) {
      return;
    }
    setPendingToggleId(service.id);
    setActionError(null);
    try {
      const updated = await updateAdminService(service.id, { active: true });
      setServices((prev) =>
        prev.map((item) => (item.id === updated.id ? updated : item))
      );
      setNotice(`Le service « ${updated.name} » a été réactivé.`);
    } catch (err) {
      setActionError(
        isApiError(err)
          ? err.userMessage
          : 'Impossible de réactiver ce service.'
      );
    } finally {
      setPendingToggleId(null);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="font-headline-md text-headline-md text-primary font-bold">
            Gestion des services
          </h1>
          <p className="font-body-md text-body-md text-on-surface-variant mt-1">
            Consultez tous les services (actifs et inactifs) et accédez à leurs
            créneaux.
          </p>
        </div>

        <Link
          to="/admin/services/new"
          className="inline-flex items-center justify-center gap-2 h-11 px-5 rounded-xl bg-primary hover:bg-secondary text-on-primary font-label-md text-label-md transition-colors shrink-0"
        >
          <span className="material-symbols-outlined text-[18px]">add</span>
          <span>Ajouter un service</span>
        </Link>
      </div>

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

      {loading && (
        <div
          role="status"
          aria-live="polite"
          className="bg-surface-container-lowest rounded-2xl p-10 text-center shadow-sm text-on-surface-variant font-body-md"
        >
          Chargement des services...
        </div>
      )}

      {!loading && error && (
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
            onClick={() => void loadServices()}
            className="h-10 px-5 rounded-xl bg-primary text-on-primary hover:bg-secondary font-label-md text-label-md transition-colors cursor-pointer shrink-0"
          >
            Réessayer
          </button>
        </div>
      )}

      {!loading && !error && services.length === 0 && (
        <div className="bg-surface-container-lowest rounded-2xl p-10 text-center shadow-sm space-y-4">
          <span className="material-symbols-outlined text-[36px] text-outline">
            category
          </span>
          <div className="space-y-1">
            <h2 className="font-title-md text-title-md text-primary font-semibold">
              Aucun service enregistré
            </h2>
            <p className="font-body-md text-body-md text-on-surface-variant">
              Créez un premier service pour commencer à ouvrir des créneaux.
            </p>
          </div>
          <div>
            <Link
              to="/admin/services/new"
              className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-primary hover:bg-secondary text-on-primary font-label-md text-label-md transition-colors"
            >
              <span className="material-symbols-outlined text-[18px]">add</span>
              <span>Ajouter un service</span>
            </Link>
          </div>
        </div>
      )}

      {!loading && !error && services.length > 0 && (
        <div className="bg-surface-container-lowest rounded-2xl shadow-sm overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-surface-container-high bg-surface-container-low/60 font-label-md text-label-md text-on-surface-variant">
                  <th className="py-3.5 px-5 font-semibold">Nom</th>
                  <th className="py-3.5 px-5 font-semibold">Description</th>
                  <th className="py-3.5 px-5 font-semibold">Fuseau horaire</th>
                  <th className="py-3.5 px-5 font-semibold">Statut</th>
                  <th className="py-3.5 px-5 font-semibold text-right">
                    Actions
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-surface-container-high font-body-md text-body-md">
                {services.map((service) => {
                  const isBusy = pendingToggleId === service.id;
                  return (
                    <tr
                      key={service.id}
                      className="hover:bg-surface-container-low/40 transition-colors"
                    >
                      <td className="py-4 px-5 font-semibold text-primary">
                        {service.name}
                      </td>
                      <td className="py-4 px-5 text-on-surface-variant max-w-xs">
                        {service.description ? (
                          <span>{service.description}</span>
                        ) : (
                          <span className="italic text-outline">
                            Aucune description
                          </span>
                        )}
                      </td>
                      <td className="py-4 px-5 text-on-surface-variant whitespace-nowrap">
                        {service.timezone}
                      </td>
                      <td className="py-4 px-5 whitespace-nowrap">
                        {service.active ? (
                          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-tertiary-fixed text-on-tertiary-fixed font-label-sm text-label-sm font-semibold">
                            <span className="material-symbols-outlined text-[14px]">
                              check_circle
                            </span>
                            <span>Actif</span>
                          </span>
                        ) : (
                          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-surface-container-high text-on-surface-variant font-label-sm text-label-sm font-semibold">
                            <span className="material-symbols-outlined text-[14px]">
                              pause_circle
                            </span>
                            <span>Inactif</span>
                          </span>
                        )}
                      </td>
                      <td className="py-4 px-5 text-right whitespace-nowrap">
                        <div className="inline-flex items-center justify-end gap-2">
                          <Link
                            to={`/admin/services/${service.id}/slots`}
                            className="inline-flex items-center gap-1.5 h-9 px-3 rounded-lg bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md transition-colors"
                          >
                            <span className="material-symbols-outlined text-[16px] text-secondary">
                              calendar_month
                            </span>
                            <span>Voir les créneaux</span>
                          </Link>

                          <Link
                            to={`/admin/services/${service.id}/edit`}
                            className="inline-flex items-center gap-1.5 h-9 px-3 rounded-lg bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md transition-colors"
                          >
                            <span className="material-symbols-outlined text-[16px]">
                              edit
                            </span>
                            <span>Modifier</span>
                          </Link>

                          {service.active ? (
                            <button
                              type="button"
                              disabled={isBusy}
                              onClick={() => {
                                setDialogError(null);
                                setServiceToDeactivate(service);
                              }}
                              className="inline-flex items-center gap-1.5 h-9 px-3 rounded-lg bg-error-container hover:opacity-90 disabled:opacity-60 text-on-error-container font-label-md text-label-md transition-opacity cursor-pointer"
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
                              onClick={() => void handleActivate(service)}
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
        isOpen={Boolean(serviceToDeactivate)}
        title="Désactiver ce service ?"
        message={
          serviceToDeactivate
            ? `Le service « ${serviceToDeactivate.name} » ne sera plus proposé à la réservation publique, mais son historique sera conservé.`
            : ''
        }
        confirmLabel="Confirmer la désactivation"
        busy={pendingToggleId !== null}
        error={dialogError}
        onConfirm={() => void handleConfirmDeactivate()}
        onCancel={() => {
          if (pendingToggleId === null) {
            setServiceToDeactivate(null);
            setDialogError(null);
          }
        }}
      />
    </div>
  );
};
