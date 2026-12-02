import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { fetchPublicServices, isApiError } from '../services/api';
import { ServiceResponse } from '../types/api';

export const ServicesPage: React.FC = () => {
  const [services, setServices] = useState<ServiceResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadServices = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchPublicServices();
      setServices(data);
    } catch (err) {
      setError(
        isApiError(err)
          ? err.userMessage
          : 'Impossible de charger les services disponibles.'
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadServices();
  }, [loadServices]);

  return (
    <div className="w-full max-w-[1280px] mx-auto px-6 lg:px-12 py-10">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 mb-10">
        <div>
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-surface-container-high text-primary font-label-sm text-label-sm mb-3">
            <span className="material-symbols-outlined text-[16px] text-secondary">
              category
            </span>
            <span>Catalogue des services</span>
          </div>
          <h1 className="font-headline-lg text-headline-lg text-primary tracking-tight">
            Choisissez un service
          </h1>
          <p className="font-body-md text-body-md text-on-surface-variant mt-1">
            Sélectionnez un service pour consulter les dates et créneaux disponibles.
          </p>
        </div>
        <Link
          to="/"
          className="inline-flex items-center gap-2 h-11 px-4 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md transition-colors self-start sm:self-auto"
        >
          <span className="material-symbols-outlined text-[18px]">
            arrow_back
          </span>
          <span>Retour à l&apos;accueil</span>
        </Link>
      </div>

      {loading && (
        <div
          role="status"
          aria-live="polite"
          className="bg-surface-container-lowest rounded-2xl p-10 text-center shadow-sm text-on-surface-variant font-body-md"
        >
          Chargement des services disponibles...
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
        <div className="bg-surface-container-lowest rounded-2xl p-10 text-center shadow-sm space-y-2">
          <span className="material-symbols-outlined text-[36px] text-outline">
            event_busy
          </span>
          <h2 className="font-title-md text-title-md text-primary font-semibold">
            Aucun service disponible pour le moment
          </h2>
          <p className="font-body-md text-body-md text-on-surface-variant">
            Veuillez réessayer ultérieurement.
          </p>
        </div>
      )}

      {!loading && !error && services.length > 0 && (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
          {services.map((service) => (
            <article
              key={service.id}
              className="rounded-2xl bg-surface-container-lowest p-7 shadow-sm hover:shadow-md transition-shadow flex flex-col justify-between gap-6"
            >
              <div>
                <div className="flex items-center justify-between gap-3 mb-3">
                  <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-surface-container text-on-surface-variant font-label-sm text-label-sm">
                    <span className="material-symbols-outlined text-[15px] text-secondary">
                      public
                    </span>
                    <span>{service.timezone}</span>
                  </span>
                </div>
                <h2 className="font-title-md text-title-md text-primary font-bold mb-2">
                  {service.name}
                </h2>
                {service.description && (
                  <p className="font-body-md text-body-md text-on-surface-variant leading-relaxed">
                    {service.description}
                  </p>
                )}
              </div>

              <div className="pt-2 flex justify-end">
                <Link
                  to={`/services/${service.id}/slots`}
                  className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-primary text-on-primary hover:bg-secondary transition-colors font-label-md text-label-md"
                >
                  <span>Voir les créneaux</span>
                  <span className="material-symbols-outlined text-[18px]">
                    arrow_forward
                  </span>
                </Link>
              </div>
            </article>
          ))}
        </div>
      )}
    </div>
  );
};
