import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { fetchPublicServices, isApiError } from '../services/api';
import { ServiceResponse } from '../types/api';

interface WelcomePageProps {
  onSearchCode: (code: string) => void;
}

export const WelcomePage: React.FC<WelcomePageProps> = ({ onSearchCode }) => {
  const [services, setServices] = useState<ServiceResponse[]>([]);
  const [loadingServices, setLoadingServices] = useState(true);
  const [servicesError, setServicesError] = useState<string | null>(null);
  const [lookupInput, setLookupInput] = useState('');

  const loadServices = useCallback(async () => {
    setLoadingServices(true);
    setServicesError(null);
    try {
      const data = await fetchPublicServices();
      setServices(data);
    } catch (err) {
      setServicesError(
        isApiError(err)
          ? err.userMessage
          : 'Impossible de charger les services disponibles.'
      );
    } finally {
      setLoadingServices(false);
    }
  }, []);

  useEffect(() => {
    void loadServices();
  }, [loadServices]);

  const handleQuickLookupSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    onSearchCode(lookupInput.trim());
  };

  return (
    <div className="flex flex-col w-full">
      {/* Hero */}
      <section className="relative w-full bg-surface overflow-hidden py-14 lg:py-20">
        <div className="absolute -top-32 right-0 w-[580px] h-[580px] rounded-full bg-gradient-to-br from-secondary/10 via-surface-container to-transparent blur-3xl pointer-events-none"></div>
        <div className="max-w-[1280px] mx-auto px-6 lg:px-12 relative z-10">
          <div className="max-w-2xl flex flex-col items-start gap-6">
            <div className="inline-flex items-center gap-2.5 px-3.5 py-1.5 rounded-full bg-surface-container-high text-primary font-label-sm text-label-sm shadow-sm">
              <span className="w-2 h-2 rounded-full bg-on-tertiary-container"></span>
              <span>Portail de réservation de rendez-vous</span>
            </div>
            <div className="space-y-4">
              <h1 className="font-headline-lg text-headline-lg text-primary tracking-tight leading-tight">
                Prenez votre rendez-vous en quelques étapes
              </h1>
              <p className="font-body-lg text-body-lg text-on-surface-variant leading-relaxed">
                Consultez les services disponibles, choisissez une date et un créneau libre, puis confirmez votre réservation sans créer de compte.
              </p>
            </div>
            <div className="flex flex-wrap items-center gap-4 pt-2">
              <Link
                to="/services"
                className="inline-flex items-center justify-center gap-2.5 h-12 px-7 rounded-xl bg-primary text-on-primary font-label-lg text-label-lg shadow-md hover:bg-secondary transition-all"
              >
                <span className="material-symbols-outlined text-[20px]">
                  calendar_month
                </span>
                <span>Prendre un rendez-vous</span>
              </Link>
              <a
                href="#recherche-reservation"
                className="inline-flex items-center justify-center gap-2.5 h-12 px-6 rounded-xl bg-surface-container-lowest text-on-surface font-label-lg text-label-lg shadow-sm hover:bg-surface-container transition-all"
              >
                <span className="material-symbols-outlined text-[20px] text-secondary">
                  manage_search
                </span>
                <span>Consulter / annuler un rendez-vous</span>
              </a>
            </div>
          </div>
        </div>
      </section>

      {/* Quick lookup */}
      <section className="w-full -mt-4 relative z-20" id="recherche-reservation">
        <div className="max-w-[1280px] mx-auto px-6 lg:px-12">
          <div className="bg-surface-container-lowest rounded-2xl p-6 lg:p-8 shadow-xl">
            <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-center">
              <div className="lg:col-span-5 flex items-center gap-4">
                <div className="w-12 h-12 rounded-xl bg-surface-container-high flex items-center justify-center text-secondary shrink-0">
                  <span className="material-symbols-outlined text-[26px]">
                    confirmation_number
                  </span>
                </div>
                <div>
                  <h2 className="font-title-md text-title-md text-primary font-bold">
                    Déjà un rendez-vous ?
                  </h2>
                  <p className="font-body-md text-body-md text-on-surface-variant">
                    Retrouvez ou annulez votre réservation grâce à votre code de confirmation.
                  </p>
                </div>
              </div>
              <div className="lg:col-span-7">
                <form
                  className="flex flex-col sm:flex-row items-center gap-3"
                  onSubmit={handleQuickLookupSubmit}
                >
                  <div className="relative w-full">
                    <label htmlFor="quick-lookup-code" className="sr-only">
                      Code de confirmation
                    </label>
                    <span className="material-symbols-outlined absolute left-3.5 top-1/2 -translate-y-1/2 text-on-surface-variant text-[20px]">
                      pin
                    </span>
                    <input
                      id="quick-lookup-code"
                      value={lookupInput}
                      onChange={(e) => setLookupInput(e.target.value)}
                      className="w-full h-12 pl-11 pr-4 rounded-xl bg-surface-container-low text-on-surface font-body-md text-body-md focus:bg-surface-container-lowest focus:outline-none focus:ring-2 focus:ring-secondary/40 transition-all placeholder:text-outline"
                      placeholder="Saisissez votre code de confirmation"
                      type="text"
                    />
                  </div>
                  <button
                    className="w-full sm:w-auto shrink-0 h-12 px-6 rounded-xl bg-secondary text-on-secondary font-label-lg text-label-lg hover:bg-primary transition-all flex items-center justify-center gap-2 shadow-sm cursor-pointer"
                    type="submit"
                  >
                    <span className="material-symbols-outlined text-[18px]">
                      search
                    </span>
                    <span>Rechercher</span>
                  </button>
                </form>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* How it works */}
      <section className="w-full py-16 lg:py-20 bg-surface">
        <div className="max-w-[1280px] mx-auto px-6 lg:px-12">
          <div className="mb-10">
            <h2 className="font-headline-md text-headline-md text-primary font-bold tracking-tight">
              Comment ça marche ?
            </h2>
            <p className="font-body-md text-body-md text-on-surface-variant mt-1">
              Trois étapes simples pour réserver votre créneau.
            </p>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
            <div className="rounded-2xl bg-surface-container-lowest p-7 shadow-sm space-y-3">
              <div className="flex items-center justify-between">
                <span className="material-symbols-outlined text-[28px] text-primary">
                  category
                </span>
                <span className="font-headline-md text-headline-md font-bold text-surface-container-highest">
                  01
                </span>
              </div>
              <h3 className="font-title-md text-title-md text-primary font-bold">
                Choisir un service et une date
              </h3>
              <p className="font-body-md text-body-md text-on-surface-variant leading-relaxed">
                Parcourez la liste des services actifs et sélectionnez la journée souhaitée.
              </p>
            </div>

            <div className="rounded-2xl bg-surface-container-lowest p-7 shadow-sm space-y-3">
              <div className="flex items-center justify-between">
                <span className="material-symbols-outlined text-[28px] text-secondary">
                  schedule
                </span>
                <span className="font-headline-md text-headline-md font-bold text-surface-container-highest">
                  02
                </span>
              </div>
              <h3 className="font-title-md text-title-md text-primary font-bold">
                Sélectionner un créneau et renseigner ses coordonnées
              </h3>
              <p className="font-body-md text-body-md text-on-surface-variant leading-relaxed">
                Choisissez une plage horaire libre puis saisissez votre nom complet et votre email.
              </p>
            </div>

            <div className="rounded-2xl bg-surface-container-lowest p-7 shadow-sm space-y-3">
              <div className="flex items-center justify-between">
                <span className="material-symbols-outlined text-[28px] text-on-tertiary-container">
                  verified
                </span>
                <span className="font-headline-md text-headline-md font-bold text-surface-container-highest">
                  03
                </span>
              </div>
              <h3 className="font-title-md text-title-md text-primary font-bold">
                Conserver le code de confirmation
              </h3>
              <p className="font-body-md text-body-md text-on-surface-variant leading-relaxed">
                Un code unique s&apos;affiche une seule fois pour consulter ou annuler votre rendez-vous.
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* Active Services */}
      <section
        className="w-full py-16 bg-surface-container-low"
        id="services-disponibles"
      >
        <div className="max-w-[1280px] mx-auto px-6 lg:px-12">
          <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 mb-10">
            <div>
              <h2 className="font-headline-md text-headline-md text-primary font-bold tracking-tight">
                Services disponibles
              </h2>
              <p className="font-body-md text-body-md text-on-surface-variant mt-1">
                Choisissez un service pour voir ses créneaux disponibles.
              </p>
            </div>
            <Link
              to="/services"
              className="font-label-md text-label-md text-secondary hover:text-primary font-semibold transition-colors"
            >
              Voir tous les services →
            </Link>
          </div>

          {loadingServices && (
            <div
              role="status"
              aria-live="polite"
              className="bg-surface-container-lowest rounded-2xl p-8 text-center shadow-sm text-on-surface-variant font-body-md"
            >
              Chargement des services disponibles...
            </div>
          )}

          {!loadingServices && servicesError && (
            <div
              role="alert"
              className="bg-error-container text-on-error-container rounded-2xl p-6 flex flex-col sm:flex-row sm:items-center justify-between gap-4"
            >
              <div className="flex items-center gap-3">
                <span className="material-symbols-outlined text-[22px]">
                  error
                </span>
                <p className="font-body-md text-body-md font-medium">
                  {servicesError}
                </p>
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

          {!loadingServices && !servicesError && services.length === 0 && (
            <div className="bg-surface-container-lowest rounded-2xl p-8 text-center shadow-sm text-on-surface-variant font-body-md">
              Aucun service disponible pour le moment.
            </div>
          )}

          {!loadingServices && !servicesError && services.length > 0 && (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              {services.map((service) => (
                <article
                  key={service.id}
                  className="rounded-2xl bg-surface-container-lowest p-7 shadow-sm hover:shadow-md transition-shadow flex flex-col justify-between gap-5"
                >
                  <div>
                    <div className="flex items-center justify-between gap-2 mb-3">
                      <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-surface-container text-on-surface-variant font-label-sm text-label-sm">
                        <span className="material-symbols-outlined text-[15px] text-secondary">
                          public
                        </span>
                        <span>{service.timezone}</span>
                      </span>
                    </div>
                    <h3 className="font-title-md text-title-md text-primary font-bold mb-2">
                      {service.name}
                    </h3>
                    {service.description && (
                      <p className="font-body-md text-body-md text-on-surface-variant leading-relaxed">
                        {service.description}
                      </p>
                    )}
                  </div>

                  <div className="flex justify-end pt-1">
                    <Link
                      to={`/services/${service.id}/slots`}
                      className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-primary text-on-primary font-label-md text-label-md hover:bg-secondary transition-colors"
                    >
                      <span>Voir les créneaux</span>
                      <span className="material-symbols-outlined text-[16px]">
                        arrow_forward
                      </span>
                    </Link>
                  </div>
                </article>
              ))}
            </div>
          )}
        </div>
      </section>
    </div>
  );
};
