import React, { useCallback, useEffect, useState } from 'react';
import {
  Link,
  useLocation,
  useNavigate,
  useParams,
  useSearchParams,
} from 'react-router-dom';
import {
  fetchAvailableSlots,
  fetchPublicServices,
  isApiError,
} from '../services/api';
import { ServiceResponse, SlotResponse } from '../types/api';
import {
  formatFrenchFullDate,
  formatWeekRangeTitle,
  getMondayIsoDate,
  getTodayIsoDate,
  getWeekDaysFromMonday,
  isValidIsoDate,
  parseIsoDate,
  toIsoDate,
} from '../utils/dateUtils';

interface SelectSlotLocationState {
  conflictMessage?: string;
}

export const SelectSlotPage: React.FC = () => {
  const { serviceId: serviceIdParam } = useParams<{ serviceId: string }>();
  const [searchParams, setSearchParams] = useSearchParams();
  const location = useLocation();
  const navigate = useNavigate();

  const parsedServiceId = Number(serviceIdParam);
  const hasValidServiceId =
    Number.isInteger(parsedServiceId) && parsedServiceId > 0;

  const locationState = (location.state as SelectSlotLocationState | null) ?? null;
  const [conflictBanner, setConflictBanner] = useState<string | null>(
    locationState?.conflictMessage ?? null
  );

  const [services, setServices] = useState<ServiceResponse[]>([]);
  const [loadingService, setLoadingService] = useState(true);
  const [serviceError, setServiceError] = useState<string | null>(null);
  const [showServiceSelector, setShowServiceSelector] = useState(false);

  const selectedService =
    services.find((s) => s.id === parsedServiceId) ?? null;
  const todayIso = getTodayIsoDate(selectedService?.timezone);

  const queryDate = searchParams.get('date');
  const initialDate =
    queryDate && isValidIsoDate(queryDate) && queryDate >= todayIso
      ? queryDate
      : todayIso;

  const [selectedDate, setSelectedDate] = useState<string>(initialDate);
  const [mondayIso, setMondayIso] = useState<string>(() =>
    getMondayIsoDate(initialDate)
  );

  const [slots, setSlots] = useState<SlotResponse[]>([]);
  const [loadingSlots, setLoadingSlots] = useState(false);
  const [slotsError, setSlotsError] = useState<string | null>(null);
  const [slotsNotFound, setSlotsNotFound] = useState(false);
  const [slotsReloadTick, setSlotsReloadTick] = useState(0);

  useEffect(() => {
    setConflictBanner(locationState?.conflictMessage ?? null);
  }, [locationState?.conflictMessage]);

  useEffect(() => {
    const paramDate = searchParams.get('date');
    if (paramDate && isValidIsoDate(paramDate) && paramDate >= todayIso) {
      setSelectedDate(paramDate);
      setMondayIso(getMondayIsoDate(paramDate));
    }
  }, [searchParams, todayIso]);

  const loadServices = useCallback(async () => {
    if (!hasValidServiceId) {
      setLoadingService(false);
      setServiceError('Identifiant de service invalide.');
      return;
    }
    setLoadingService(true);
    setServiceError(null);
    try {
      const list = await fetchPublicServices();
      setServices(list);
      if (!list.some((s) => s.id === parsedServiceId)) {
        setServiceError('Ce service est introuvable ou n’est plus disponible.');
      }
    } catch (err) {
      setServiceError(
        isApiError(err)
          ? err.userMessage
          : 'Impossible de charger les informations du service.'
      );
    } finally {
      setLoadingService(false);
    }
  }, [hasValidServiceId, parsedServiceId]);

  useEffect(() => {
    void loadServices();
  }, [loadServices]);

  useEffect(() => {
    if (!hasValidServiceId) return;
    let active = true;
    setLoadingSlots(true);
    setSlotsError(null);
    setSlotsNotFound(false);

    fetchAvailableSlots(parsedServiceId, selectedDate)
      .then((data) => {
        if (!active) return;
        setSlots(data);
      })
      .catch((err) => {
        if (!active) return;
        setSlots([]);
        if (isApiError(err) && err.status === 404) {
          setSlotsNotFound(true);
        }
        setSlotsError(
          isApiError(err)
            ? err.userMessage
            : 'Impossible de charger les créneaux disponibles.'
        );
      })
      .finally(() => {
        if (!active) return;
        setLoadingSlots(false);
      });

    return () => {
      active = false;
    };
  }, [hasValidServiceId, parsedServiceId, selectedDate, slotsReloadTick]);

  const handleSelectDate = (nextDate: string) => {
    if (!isValidIsoDate(nextDate) || nextDate < todayIso) return;
    setConflictBanner(null);
    setSelectedDate(nextDate);
    setMondayIso(getMondayIsoDate(nextDate));
    setSearchParams({ date: nextDate }, { replace: true });
  };

  const handleShiftWeek = (deltaDays: number) => {
    const monday = parseIsoDate(mondayIso);
    monday.setDate(monday.getDate() + deltaDays);
    const nextMonday = toIsoDate(monday);
    setMondayIso(nextMonday);

    const candidateDays = getWeekDaysFromMonday(nextMonday);
    const firstValidDay = candidateDays.find((d) => d.isoDate >= todayIso);
    if (firstValidDay) {
      handleSelectDate(firstValidDay.isoDate);
    }
  };

  const handleResetToday = () => {
    handleSelectDate(todayIso);
  };

  const handleChooseSlot = (slot: SlotResponse) => {
    navigate(`/booking/${slot.id}`, {
      state: {
        serviceId: parsedServiceId,
        date: selectedDate,
      },
    });
  };

  const weekDays = getWeekDaysFromMonday(mondayIso);
  const morningSlots = slots.filter((s) => s.startTime < '12:30');
  const afternoonSlots = slots.filter((s) => s.startTime >= '12:30');

  if (!hasValidServiceId || (!loadingService && serviceError && !selectedService) || slotsNotFound) {
    return (
      <div className="w-full max-w-[820px] mx-auto px-6 py-12">
        <div
          role="alert"
          className="bg-surface-container-lowest rounded-2xl p-8 shadow-md space-y-5 text-center"
        >
          <span className="material-symbols-outlined text-[40px] text-error">
            event_busy
          </span>
          <h1 className="font-headline-md text-headline-md text-primary font-bold">
            Service introuvable
          </h1>
          <p className="font-body-md text-body-md text-on-surface-variant">
            {serviceError ?? slotsError ?? 'Ce service n’est plus disponible.'}
          </p>
          <div className="flex flex-wrap items-center justify-center gap-3 pt-2">
            {serviceError && hasValidServiceId && (
              <button
                type="button"
                onClick={() => void loadServices()}
                className="h-11 px-5 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md cursor-pointer"
              >
                Réessayer
              </button>
            )}
            <Link
              to="/services"
              className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-primary text-on-primary hover:bg-secondary font-label-md text-label-md"
            >
              <span>Choisir un autre service</span>
            </Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="flex flex-col w-full">
      {/* Breadcrumb */}
      <div className="w-full bg-surface-container-low/70 py-4 shadow-sm">
        <div className="max-w-[1280px] mx-auto px-6 lg:px-8">
          <nav
            aria-label="Fil d'Ariane"
            className="flex flex-wrap items-center gap-2 font-label-md text-label-md"
          >
            <Link
              to="/"
              className="text-on-surface-variant hover:text-primary transition-colors flex items-center gap-1.5"
            >
              <span className="material-symbols-outlined text-[16px]">home</span>
              <span>Accueil</span>
            </Link>
            <span className="material-symbols-outlined text-[14px] text-outline">
              chevron_right
            </span>
            <Link
              to="/services"
              className="text-on-surface-variant hover:text-primary transition-colors"
            >
              <span>Services</span>
            </Link>
            <span className="material-symbols-outlined text-[14px] text-outline">
              chevron_right
            </span>
            <span className="text-primary font-semibold">
              {selectedService ? selectedService.name : 'Chargement...'}
            </span>
          </nav>
        </div>
      </div>

      <div className="w-full max-w-[1280px] mx-auto px-6 lg:px-8 py-8 space-y-6">
        {conflictBanner && (
          <div
            role="alert"
            className="bg-error-container text-on-error-container rounded-2xl p-4 sm:p-5 flex items-start justify-between gap-4 shadow-sm"
          >
            <div className="flex items-start gap-3">
              <span className="material-symbols-outlined text-[22px] shrink-0 mt-0.5">
                warning
              </span>
              <p className="font-body-md text-body-md font-medium">
                {conflictBanner}
              </p>
            </div>
            <button
              type="button"
              onClick={() => setConflictBanner(null)}
              aria-label="Fermer le message"
              className="text-on-error-container/80 hover:text-on-error-container cursor-pointer"
            >
              <span className="material-symbols-outlined text-[20px]">close</span>
            </button>
          </div>
        )}

        <div>
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-secondary-fixed text-on-secondary-fixed-variant font-label-sm text-label-sm mb-2">
            <span className="material-symbols-outlined text-[14px]">
              event_available
            </span>
            <span>Étape 1 sur 3 • Choix de la date et du créneau</span>
          </div>
          <h1 className="font-headline-lg text-headline-lg text-primary tracking-tight">
            Choisissez une date et un créneau
          </h1>
          <p className="font-body-md text-body-md text-on-surface-variant mt-1">
            Sélectionnez un créneau libre pour poursuivre votre réservation.
          </p>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-start">
          {/* Sidebar: Service details */}
          <aside className="lg:col-span-4 flex flex-col gap-6">
            <div className="bg-surface-container-lowest rounded-2xl p-6 shadow-md space-y-5">
              <div className="flex items-start justify-between gap-3">
                <div className="min-w-0">
                  <span className="font-label-sm text-label-sm text-secondary uppercase tracking-wider font-semibold">
                    Service sélectionné
                  </span>
                  <h2 className="font-title-md text-title-md text-primary font-bold mt-1">
                    {selectedService ? selectedService.name : 'Chargement...'}
                  </h2>
                </div>
                <button
                  type="button"
                  onClick={() => setShowServiceSelector((prev) => !prev)}
                  className="inline-flex items-center gap-1 font-label-md text-label-md text-secondary hover:text-primary transition-colors font-semibold shrink-0 cursor-pointer"
                >
                  <span>Changer</span>
                  <span className="material-symbols-outlined text-[16px]">
                    swap_horiz
                  </span>
                </button>
              </div>

              {selectedService?.description && (
                <p className="font-body-md text-body-md text-on-surface-variant leading-relaxed">
                  {selectedService.description}
                </p>
              )}

              {showServiceSelector && services.length > 0 && (
                <div className="p-3 rounded-xl bg-surface-container-low space-y-1.5">
                  <span className="block font-label-sm text-label-sm text-on-surface-variant mb-1">
                    Changer de service :
                  </span>
                  {services.map((srv) => (
                    <button
                      key={srv.id}
                      type="button"
                      onClick={() => {
                        setShowServiceSelector(false);
                        setConflictBanner(null);
                        navigate(`/services/${srv.id}/slots?date=${selectedDate}`);
                      }}
                      className={`w-full text-left px-3 py-2 rounded-lg font-label-md text-label-md transition-colors cursor-pointer ${
                        srv.id === parsedServiceId
                          ? 'bg-primary text-on-primary font-semibold'
                          : 'hover:bg-surface-container-high text-on-surface'
                      }`}
                    >
                      {srv.name}
                    </button>
                  ))}
                </div>
              )}

              <div className="pt-4 border-t border-surface-container-low flex items-center justify-between text-body-md font-body-md">
                <span className="text-on-surface-variant flex items-center gap-2">
                  <span className="material-symbols-outlined text-[18px] text-outline">
                    public
                  </span>
                  <span>Fuseau horaire</span>
                </span>
                <span className="font-semibold text-on-surface">
                  {selectedService?.timezone ?? 'Africa/Casablanca'}
                </span>
              </div>

              <div className="pt-2">
                <Link
                  to="/services"
                  className="w-full h-11 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md flex items-center justify-center gap-2 transition-colors"
                >
                  <span className="material-symbols-outlined text-[18px]">
                    arrow_back
                  </span>
                  <span>Changer de service</span>
                </Link>
              </div>
            </div>
          </aside>

          {/* Main: Date picker & Slots */}
          <div className="lg:col-span-8 flex flex-col gap-6">
            <section className="bg-surface-container-lowest rounded-2xl p-6 shadow-md space-y-5">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                <div>
                  <h3 className="font-title-md text-title-md text-primary font-semibold">
                    {formatWeekRangeTitle(mondayIso)}
                  </h3>
                  <p className="font-label-sm text-label-sm text-on-surface-variant">
                    Sélectionnez une date à partir d&apos;aujourd&apos;hui
                  </p>
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  <label htmlFor="slot-date-input" className="sr-only">
                    Choisir une date
                  </label>
                  <input
                    id="slot-date-input"
                    type="date"
                    min={todayIso}
                    value={selectedDate}
                    onChange={(e) => handleSelectDate(e.target.value)}
                    className="h-9 px-3 rounded-lg bg-surface-container-low text-on-surface font-label-md text-label-md focus:outline-none focus:ring-2 focus:ring-secondary/40"
                  />
                  <button
                    type="button"
                    onClick={() => handleShiftWeek(-7)}
                    aria-label="Semaine précédente"
                    className="w-9 h-9 rounded-lg bg-surface-container-low text-on-surface-variant hover:bg-surface-container hover:text-primary transition-colors flex items-center justify-center cursor-pointer"
                  >
                    <span className="material-symbols-outlined text-[18px]">
                      chevron_left
                    </span>
                  </button>
                  <button
                    type="button"
                    onClick={handleResetToday}
                    className="px-3 h-9 rounded-lg bg-surface-container-low text-on-surface font-label-md text-label-md hover:bg-surface-container transition-colors cursor-pointer"
                  >
                    Aujourd&apos;hui
                  </button>
                  <button
                    type="button"
                    onClick={() => handleShiftWeek(7)}
                    aria-label="Semaine suivante"
                    className="w-9 h-9 rounded-lg bg-surface-container-low text-on-surface-variant hover:bg-surface-container hover:text-primary transition-colors flex items-center justify-center cursor-pointer"
                  >
                    <span className="material-symbols-outlined text-[18px]">
                      chevron_right
                    </span>
                  </button>
                </div>
              </div>

              <div className="grid grid-cols-7 gap-1 sm:gap-2">
                {weekDays.map((day) => {
                  const isSelected = day.isoDate === selectedDate;
                  const isPast = day.isoDate < todayIso;

                  if (isPast) {
                    return (
                      <div
                        key={day.isoDate}
                        aria-disabled="true"
                        className="flex flex-col items-center p-1.5 sm:p-3 rounded-xl bg-surface-container-low/40 opacity-50 cursor-not-allowed text-center"
                      >
                        <span className="font-label-sm text-label-sm text-outline uppercase">
                          {day.dayShort}
                        </span>
                        <span className="font-headline-sm text-[15px] sm:text-headline-sm text-outline my-1">
                          {day.dayNumber}
                        </span>
                        <span className="font-label-sm text-[10px] text-outline">
                          Passé
                        </span>
                      </div>
                    );
                  }

                  return (
                    <button
                      key={day.isoDate}
                      type="button"
                      onClick={() => handleSelectDate(day.isoDate)}
                      aria-pressed={isSelected}
                      className={
                        isSelected
                          ? 'flex flex-col items-center p-1.5 sm:p-3 rounded-xl bg-primary text-on-primary transition-all text-center shadow-md cursor-pointer'
                          : 'flex flex-col items-center p-1.5 sm:p-3 rounded-xl bg-surface-container-low hover:bg-surface-container transition-all text-center cursor-pointer'
                      }
                    >
                      <span
                        className={
                          isSelected
                            ? 'font-label-sm text-label-sm text-on-primary/80 uppercase font-semibold'
                            : 'font-label-sm text-label-sm text-on-surface-variant uppercase'
                        }
                      >
                        {day.dayShort}
                      </span>
                      <span
                        className={
                          isSelected
                            ? 'font-headline-sm text-[15px] sm:text-headline-sm text-on-primary my-1 font-bold'
                            : 'font-headline-sm text-[15px] sm:text-headline-sm text-on-surface my-1'
                        }
                      >
                        {day.dayNumber}
                      </span>
                    </button>
                  );
                })}
              </div>
            </section>

            <section className="bg-surface-container-lowest rounded-2xl p-6 shadow-md">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between pb-6 gap-3">
                <div>
                  <h3 className="font-title-md text-title-md text-primary font-bold">
                    {formatFrenchFullDate(selectedDate)}
                  </h3>
                  <p className="font-label-sm text-label-sm text-on-surface-variant mt-0.5">
                    Cliquez sur un créneau disponible pour réserver
                  </p>
                </div>
                {!loadingSlots && !slotsError && (
                  <span className="font-label-md text-label-md text-on-surface-variant">
                    {slots.length}{' '}
                    {slots.length > 1
                      ? 'créneaux disponibles'
                      : 'créneau disponible'}
                  </span>
                )}
              </div>

              {loadingSlots && (
                <div
                  role="status"
                  aria-live="polite"
                  className="py-12 text-center text-on-surface-variant font-body-md"
                >
                  Chargement des créneaux disponibles...
                </div>
              )}

              {!loadingSlots && slotsError && (
                <div
                  role="alert"
                  className="p-5 rounded-xl bg-error-container text-on-error-container flex flex-col sm:flex-row sm:items-center justify-between gap-4"
                >
                  <div className="flex items-center gap-3">
                    <span className="material-symbols-outlined text-[22px]">
                      error
                    </span>
                    <p className="font-body-md text-body-md font-medium">
                      {slotsError}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => setSlotsReloadTick((t) => t + 1)}
                    className="h-10 px-5 rounded-xl bg-primary text-on-primary hover:bg-secondary font-label-md text-label-md transition-colors cursor-pointer shrink-0"
                  >
                    Réessayer
                  </button>
                </div>
              )}

              {!loadingSlots && !slotsError && slots.length === 0 && (
                <div className="py-12 text-center space-y-2">
                  <span className="material-symbols-outlined text-[36px] text-outline">
                    event_busy
                  </span>
                  <p className="font-title-md text-title-md text-primary font-semibold">
                    Aucun créneau disponible pour cette date
                  </p>
                  <p className="font-body-md text-body-md text-on-surface-variant">
                    Essayez une autre journée dans le sélecteur ci-dessus.
                  </p>
                </div>
              )}

              {!loadingSlots && !slotsError && slots.length > 0 && (
                <div className="space-y-8">
                  {morningSlots.length > 0 && (
                    <div>
                      <div className="flex items-center gap-2 mb-3.5">
                        <span className="material-symbols-outlined text-[20px] text-secondary">
                          wb_twilight
                        </span>
                        <h4 className="font-label-lg text-label-lg text-primary font-semibold uppercase tracking-wider">
                          Matin
                        </h4>
                        <span className="ml-auto font-label-sm text-label-sm text-on-surface-variant">
                          {morningSlots.length}{' '}
                          {morningSlots.length > 1 ? 'créneaux' : 'créneau'}
                        </span>
                      </div>
                      <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-3.5">
                        {morningSlots.map((slot) => (
                          <button
                            key={slot.id}
                            type="button"
                            onClick={() => handleChooseSlot(slot)}
                            className="group flex items-center justify-between p-3.5 rounded-xl bg-surface-container-low hover:bg-primary hover:text-on-primary transition-all text-left cursor-pointer"
                          >
                            <div className="flex flex-col">
                              <span className="font-title-md text-title-md font-semibold text-on-surface group-hover:text-on-primary">
                                {slot.startTime} - {slot.endTime}
                              </span>
                              <span className="font-label-sm text-label-sm text-on-tertiary-container group-hover:text-on-primary/90 font-medium flex items-center gap-1 mt-0.5">
                                <span className="w-1.5 h-1.5 rounded-full bg-on-tertiary-container group-hover:bg-on-primary"></span>
                                Disponible
                              </span>
                            </div>
                            <span className="material-symbols-outlined text-[20px] text-outline group-hover:text-on-primary">
                              arrow_forward
                            </span>
                          </button>
                        ))}
                      </div>
                    </div>
                  )}

                  {afternoonSlots.length > 0 && (
                    <div>
                      <div className="flex items-center gap-2 mb-3.5">
                        <span className="material-symbols-outlined text-[20px] text-secondary">
                          light_mode
                        </span>
                        <h4 className="font-label-lg text-label-lg text-primary font-semibold uppercase tracking-wider">
                          Après-midi
                        </h4>
                        <span className="ml-auto font-label-sm text-label-sm text-on-surface-variant">
                          {afternoonSlots.length}{' '}
                          {afternoonSlots.length > 1 ? 'créneaux' : 'créneau'}
                        </span>
                      </div>
                      <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-3.5">
                        {afternoonSlots.map((slot) => (
                          <button
                            key={slot.id}
                            type="button"
                            onClick={() => handleChooseSlot(slot)}
                            className="group flex items-center justify-between p-3.5 rounded-xl bg-surface-container-low hover:bg-primary hover:text-on-primary transition-all text-left cursor-pointer"
                          >
                            <div className="flex flex-col">
                              <span className="font-title-md text-title-md font-semibold text-on-surface group-hover:text-on-primary">
                                {slot.startTime} - {slot.endTime}
                              </span>
                              <span className="font-label-sm text-label-sm text-on-tertiary-container group-hover:text-on-primary/90 font-medium flex items-center gap-1 mt-0.5">
                                <span className="w-1.5 h-1.5 rounded-full bg-on-tertiary-container group-hover:bg-on-primary"></span>
                                Disponible
                              </span>
                            </div>
                            <span className="material-symbols-outlined text-[20px] text-outline group-hover:text-on-primary">
                              arrow_forward
                            </span>
                          </button>
                        ))}
                      </div>
                    </div>
                  )}
                </div>
              )}
            </section>
          </div>
        </div>
      </div>
    </div>
  );
};
