import React, { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import {
  createBooking,
  fetchPublicSlotById,
  isApiError,
} from '../services/api';
import { BookingCreatedResponse, SlotDetailResponse } from '../types/api';
import { formatFrenchFullDate } from '../utils/dateUtils';

export interface ConfirmedBookingDetails {
  booking: BookingCreatedResponse;
  name: string;
  email: string;
  serviceName: string;
  date: string;
  startTime: string;
  endTime: string;
}

interface BookingFormLocationState {
  serviceId?: number;
  date?: string;
}

interface BookingFormPageProps {
  onBookingSuccess: (details: ConfirmedBookingDetails) => void;
}

interface FieldErrors {
  name?: string;
  email?: string;
}

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export const BookingFormPage: React.FC<BookingFormPageProps> = ({
  onBookingSuccess,
}) => {
  const { slotId: slotIdParam } = useParams<{ slotId: string }>();
  const location = useLocation();
  const navigate = useNavigate();

  const parsedSlotId = Number(slotIdParam);
  const hasValidSlotId = Number.isInteger(parsedSlotId) && parsedSlotId > 0;
  const locationState = (location.state as BookingFormLocationState | null) ?? null;

  const [slot, setSlot] = useState<SlotDetailResponse | null>(null);
  const [loadingSlot, setLoadingSlot] = useState(true);
  const [slotUnavailable, setSlotUnavailable] = useState(false);
  const [slotLoadError, setSlotLoadError] = useState<string | null>(null);

  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const loadSlot = useCallback(async () => {
    if (!hasValidSlotId) {
      setLoadingSlot(false);
      setSlotUnavailable(true);
      setSlotLoadError("Ce créneau n'est plus disponible.");
      return;
    }
    setLoadingSlot(true);
    setSlotUnavailable(false);
    setSlotLoadError(null);
    try {
      const detail = await fetchPublicSlotById(parsedSlotId);
      setSlot(detail);
    } catch (err) {
      setSlot(null);
      if (isApiError(err) && err.status === 404) {
        setSlotUnavailable(true);
        setSlotLoadError("Ce créneau n'est plus disponible.");
      } else {
        setSlotLoadError(
          isApiError(err)
            ? err.userMessage
            : 'Impossible de charger les détails du créneau.'
        );
      }
    } finally {
      setLoadingSlot(false);
    }
  }, [hasValidSlotId, parsedSlotId]);

  useEffect(() => {
    void loadSlot();
  }, [loadSlot]);

  const validateForm = (): FieldErrors => {
    const errors: FieldErrors = {};
    const trimmedName = name.trim();
    const trimmedEmail = email.trim();

    if (!trimmedName) {
      errors.name = 'Veuillez saisir votre nom complet.';
    } else if (trimmedName.length > 100) {
      errors.name = 'Le nom ne doit pas dépasser 100 caractères.';
    }

    if (!trimmedEmail) {
      errors.email = 'Veuillez saisir votre adresse email.';
    } else if (trimmedEmail.length > 254) {
      errors.email = "L'adresse email ne doit pas dépasser 254 caractères.";
    } else if (!EMAIL_PATTERN.test(trimmedEmail)) {
      errors.email = 'Veuillez saisir une adresse email valide.';
    }

    return errors;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!slot || submitting) return;

    const clientErrors = validateForm();
    if (clientErrors.name || clientErrors.email) {
      setFieldErrors(clientErrors);
      setFormError(null);
      return;
    }

    setSubmitting(true);
    setFieldErrors({});
    setFormError(null);

    const trimmedName = name.trim();
    const trimmedEmail = email.trim();

    try {
      const response = await createBooking({
        slotId: slot.id,
        name: trimmedName,
        email: trimmedEmail,
      });

      onBookingSuccess({
        booking: response,
        name: trimmedName,
        email: trimmedEmail,
        serviceName: response.serviceName || slot.serviceName,
        date: response.date || slot.date,
        startTime: response.startTime || slot.startTime,
        endTime: response.endTime || slot.endTime,
      });
      navigate('/booking/confirmation', {
        state: {
          booking: response,
          name: trimmedName,
          email: trimmedEmail,
        },
      });
    } catch (err) {
      if (isApiError(err)) {
        if (err.status === 409) {
          navigate(`/services/${slot.serviceId}/slots?date=${slot.date}`, {
            replace: true,
            state: { conflictMessage: err.userMessage },
          });
          return;
        }
        if (err.status === 404) {
          navigate(`/services/${slot.serviceId}/slots?date=${slot.date}`, {
            replace: true,
            state: { conflictMessage: "Ce créneau n'est plus disponible." },
          });
          return;
        }
        if (err.status === 400 && err.errors.length > 0) {
          const nextFieldErrors: FieldErrors = {};
          const unmappedMessages: string[] = [];
          for (const item of err.errors) {
            if (item.field === 'name') {
              nextFieldErrors.name = item.message;
            } else if (item.field === 'email') {
              nextFieldErrors.email = item.message;
            } else {
              unmappedMessages.push(item.message);
            }
          }
          setFieldErrors(nextFieldErrors);
          setFormError(
            unmappedMessages.length > 0
              ? unmappedMessages.join(' ')
              : err.userMessage
          );
          return;
        }
        setFormError(err.userMessage);
      } else {
        setFormError('Une erreur est survenue lors de la réservation.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const backToSlotsUrl = slot
    ? `/services/${slot.serviceId}/slots?date=${slot.date}`
    : locationState?.serviceId
    ? `/services/${locationState.serviceId}/slots${
        locationState.date ? `?date=${locationState.date}` : ''
      }`
    : '/services';

  if (loadingSlot) {
    return (
      <div className="w-full max-w-[780px] mx-auto px-6 py-16">
        <div
          role="status"
          aria-live="polite"
          className="bg-surface-container-lowest rounded-2xl p-10 text-center shadow-sm text-on-surface-variant font-body-md"
        >
          Chargement des détails du créneau...
        </div>
      </div>
    );
  }

  if (slotUnavailable || !slot) {
    return (
      <div className="w-full max-w-[780px] mx-auto px-6 py-16">
        <div
          role="alert"
          className="bg-surface-container-lowest rounded-2xl p-8 shadow-md text-center space-y-5"
        >
          <span className="material-symbols-outlined text-[40px] text-error">
            event_busy
          </span>
          <h1 className="font-headline-md text-headline-md text-primary font-bold">
            {slotUnavailable
              ? "Ce créneau n'est plus disponible"
              : 'Impossible de charger le créneau'}
          </h1>
          {slotLoadError && !slotUnavailable && (
            <p className="font-body-md text-body-md text-on-surface-variant">
              {slotLoadError}
            </p>
          )}
          <div className="flex flex-wrap items-center justify-center gap-3 pt-2">
            {!slotUnavailable && hasValidSlotId && (
              <button
                type="button"
                onClick={() => void loadSlot()}
                className="h-11 px-5 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md cursor-pointer"
              >
                Réessayer
              </button>
            )}
            <Link
              to={backToSlotsUrl}
              className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-primary text-on-primary hover:bg-secondary font-label-md text-label-md"
            >
              <span className="material-symbols-outlined text-[18px]">
                arrow_back
              </span>
              <span>Retour aux créneaux</span>
            </Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="flex flex-col w-full">
      <div className="w-full max-w-[1100px] mx-auto px-6 lg:px-8 py-8 md:py-12">
        {/* Stepper */}
        <div className="mb-10">
          <div className="bg-surface-container-lowest p-6 rounded-xl shadow-sm flex flex-col md:flex-row items-center justify-between gap-4">
            <div className="flex items-center gap-3 w-full md:w-auto">
              <div className="w-9 h-9 rounded-full bg-tertiary-fixed text-on-tertiary-fixed flex items-center justify-center shrink-0 font-label-md">
                <span className="material-symbols-outlined text-[20px]">
                  check
                </span>
              </div>
              <div className="flex flex-col min-w-0">
                <span className="font-label-sm text-label-sm text-outline uppercase tracking-wider">
                  Étape 1
                </span>
                <span className="font-label-lg text-label-lg text-on-surface font-semibold truncate">
                  Service &amp; Créneau
                </span>
              </div>
            </div>

            <div className="hidden md:block flex-1 h-[2px] bg-secondary mx-3"></div>

            <div className="flex items-center gap-3 w-full md:w-auto">
              <div className="w-9 h-9 rounded-full bg-primary text-on-primary flex items-center justify-center shrink-0 font-label-md shadow-sm">
                <span className="font-label-lg text-label-lg font-bold">2</span>
              </div>
              <div className="flex flex-col min-w-0">
                <span className="font-label-sm text-label-sm text-secondary font-semibold uppercase tracking-wider">
                  Étape 2 • En cours
                </span>
                <span className="font-label-lg text-label-lg text-primary font-bold truncate">
                  Vos coordonnées
                </span>
              </div>
            </div>

            <div className="hidden md:block flex-1 h-[2px] bg-surface-container-high mx-3"></div>

            <div className="flex items-center gap-3 w-full md:w-auto opacity-50">
              <div className="w-9 h-9 rounded-full bg-surface-container-high text-on-surface-variant flex items-center justify-center shrink-0 font-label-md">
                <span className="font-label-lg text-label-lg font-medium">
                  3
                </span>
              </div>
              <div className="flex flex-col min-w-0">
                <span className="font-label-sm text-label-sm text-on-surface-variant uppercase tracking-wider">
                  Étape 3
                </span>
                <span className="font-label-lg text-label-lg text-on-surface truncate">
                  Confirmation
                </span>
              </div>
            </div>
          </div>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-start">
          {/* Form */}
          <section className="lg:col-span-7 flex flex-col gap-6">
            <div className="bg-surface-container-lowest rounded-xl p-6 sm:p-8 shadow-sm flex flex-col">
              <div className="mb-8">
                <h1 className="font-headline-md text-headline-md text-primary tracking-tight">
                  Finaliser votre réservation
                </h1>
                <p className="font-body-md text-body-md text-on-surface-variant mt-2">
                  Renseignez votre nom complet et votre adresse email pour confirmer ce créneau.
                </p>
              </div>

              {formError && (
                <div
                  role="alert"
                  className="mb-6 p-4 rounded-xl bg-error-container text-on-error-container font-body-md text-body-md flex items-center gap-2.5"
                >
                  <span className="material-symbols-outlined text-[20px]">
                    error
                  </span>
                  <span>{formError}</span>
                </div>
              )}

              <form
                className="space-y-6"
                id="booking-form"
                noValidate
                onSubmit={handleSubmit}
              >
                <div className="space-y-2">
                  <label
                    className="flex items-center justify-between font-label-md text-label-md text-on-surface font-semibold"
                    htmlFor="booking-name"
                  >
                    <span>
                      Nom complet <span className="text-error">*</span>
                    </span>
                    <span className="font-label-sm text-label-sm text-outline">
                      Max 100 car.
                    </span>
                  </label>
                  <div className="relative">
                    <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-outline">
                      <span className="material-symbols-outlined text-[20px]">
                        person
                      </span>
                    </div>
                    <input
                      id="booking-name"
                      name="name"
                      type="text"
                      maxLength={100}
                      required
                      value={name}
                      onChange={(e) => {
                        setName(e.target.value);
                        if (fieldErrors.name) {
                          setFieldErrors((prev) => ({ ...prev, name: undefined }));
                        }
                      }}
                      aria-invalid={Boolean(fieldErrors.name)}
                      aria-describedby={
                        fieldErrors.name ? 'booking-name-error' : undefined
                      }
                      placeholder="Nom et Prénom"
                      className={`w-full h-12 pl-11 pr-4 bg-surface-container-low rounded-lg font-body-md text-body-md text-on-surface placeholder:text-outline focus:outline-none focus:ring-2 focus:ring-secondary/40 focus:bg-surface-container-lowest shadow-sm transition-all ${
                        fieldErrors.name ? 'ring-2 ring-error' : ''
                      }`}
                    />
                  </div>
                  {fieldErrors.name && (
                    <p
                      id="booking-name-error"
                      role="alert"
                      className="font-label-sm text-label-sm text-error font-medium"
                    >
                      {fieldErrors.name}
                    </p>
                  )}
                </div>

                <div className="space-y-2">
                  <label
                    className="flex items-center justify-between font-label-md text-label-md text-on-surface font-semibold"
                    htmlFor="booking-email"
                  >
                    <span>
                      Adresse email <span className="text-error">*</span>
                    </span>
                    <span className="font-label-sm text-label-sm text-outline">
                      Max 254 car.
                    </span>
                  </label>
                  <div className="relative">
                    <div className="absolute inset-y-0 left-0 pl-3.5 flex items-center pointer-events-none text-outline">
                      <span className="material-symbols-outlined text-[20px]">
                        alternate_email
                      </span>
                    </div>
                    <input
                      id="booking-email"
                      name="email"
                      type="email"
                      maxLength={254}
                      required
                      value={email}
                      onChange={(e) => {
                        setEmail(e.target.value);
                        if (fieldErrors.email) {
                          setFieldErrors((prev) => ({ ...prev, email: undefined }));
                        }
                      }}
                      aria-invalid={Boolean(fieldErrors.email)}
                      aria-describedby={
                        fieldErrors.email ? 'booking-email-error' : undefined
                      }
                      placeholder="utilisateur@example.com"
                      className={`w-full h-12 pl-11 pr-4 bg-surface-container-low rounded-lg font-body-md text-body-md text-on-surface placeholder:text-outline focus:outline-none focus:ring-2 focus:ring-secondary/40 focus:bg-surface-container-lowest shadow-sm transition-all ${
                        fieldErrors.email ? 'ring-2 ring-error' : ''
                      }`}
                    />
                  </div>
                  {fieldErrors.email && (
                    <p
                      id="booking-email-error"
                      role="alert"
                      className="font-label-sm text-label-sm text-error font-medium"
                    >
                      {fieldErrors.email}
                    </p>
                  )}
                </div>

                <div className="p-4 rounded-xl bg-surface-container flex items-start gap-3.5">
                  <div className="w-8 h-8 rounded bg-primary-container text-on-primary flex items-center justify-center shrink-0 mt-0.5">
                    <span className="material-symbols-outlined text-[18px]">
                      verified
                    </span>
                  </div>
                  <div className="space-y-1">
                    <h2 className="font-label-lg text-label-lg text-primary font-bold">
                      Code de confirmation unique
                    </h2>
                    <p className="font-body-md text-body-md text-on-surface-variant leading-relaxed">
                      Aucun compte requis. Un code de confirmation sera affiché à l&apos;étape suivante. Conservez ce code, il ne sera plus affiché.
                    </p>
                  </div>
                </div>

                <div className="pt-4 flex flex-col-reverse sm:flex-row items-center justify-between gap-4">
                  <Link
                    to={backToSlotsUrl}
                    className="w-full sm:w-auto h-12 px-6 rounded-lg bg-surface-container text-on-surface hover:bg-surface-container-high transition-colors font-label-md text-label-md flex items-center justify-center gap-2"
                  >
                    <span className="material-symbols-outlined text-[18px]">
                      arrow_back
                    </span>
                    <span>Retour aux créneaux</span>
                  </Link>
                  <button
                    className="w-full sm:w-auto min-w-[240px] h-12 px-8 rounded-lg font-label-lg text-label-lg shadow-sm transition-all flex items-center justify-center gap-2 cursor-pointer bg-primary hover:bg-secondary disabled:opacity-60 text-on-primary"
                    id="submit-btn"
                    disabled={submitting}
                    type="submit"
                  >
                    <span className="font-semibold">
                      {submitting
                        ? 'Enregistrement en cours...'
                        : 'Confirmer la réservation'}
                    </span>
                    {!submitting && (
                      <span className="material-symbols-outlined text-[20px]">
                        arrow_forward
                      </span>
                    )}
                    {submitting && (
                      <svg
                        className="animate-spin h-5 w-5 text-on-primary"
                        fill="none"
                        viewBox="0 0 24 24"
                        xmlns="http://www.w3.org/2000/svg"
                      >
                        <circle
                          className="opacity-25"
                          cx="12"
                          cy="12"
                          r="10"
                          stroke="currentColor"
                          strokeWidth="4"
                        ></circle>
                        <path
                          className="opacity-75"
                          d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"
                          fill="currentColor"
                        ></path>
                      </svg>
                    )}
                  </button>
                </div>
              </form>
            </div>
          </section>

          {/* Summary */}
          <aside className="lg:col-span-5 lg:sticky lg:top-28 space-y-6">
            <div className="bg-surface-container-lowest rounded-xl p-6 shadow-sm overflow-hidden relative">
              <div className="flex items-center justify-between pb-5 border-b border-surface-container-high">
                <div className="flex items-center gap-2.5">
                  <span className="material-symbols-outlined text-primary text-[24px]">
                    event_available
                  </span>
                  <h2 className="font-title-md text-title-md text-primary font-bold">
                    Récapitulatif du créneau
                  </h2>
                </div>
              </div>

              <div className="py-5 space-y-4">
                <div className="flex items-start gap-3">
                  <div className="w-8 h-8 rounded-lg bg-surface-container-low flex items-center justify-center text-primary shrink-0">
                    <span className="material-symbols-outlined text-[18px]">
                      category
                    </span>
                  </div>
                  <div className="flex flex-col min-w-0">
                    <span className="font-label-sm text-label-sm text-outline">
                      Service
                    </span>
                    <span className="font-label-lg text-label-lg text-on-surface font-semibold">
                      {slot.serviceName}
                    </span>
                  </div>
                </div>

                <div className="flex items-start gap-3">
                  <div className="w-8 h-8 rounded-lg bg-surface-container-low flex items-center justify-center text-primary shrink-0">
                    <span className="material-symbols-outlined text-[18px]">
                      calendar_month
                    </span>
                  </div>
                  <div className="flex flex-col min-w-0">
                    <span className="font-label-sm text-label-sm text-outline">
                      Date
                    </span>
                    <span className="font-label-lg text-label-lg text-on-surface font-semibold">
                      {formatFrenchFullDate(slot.date)}
                    </span>
                  </div>
                </div>

                <div className="flex items-start gap-3">
                  <div className="w-8 h-8 rounded-lg bg-surface-container-low flex items-center justify-center text-secondary shrink-0">
                    <span className="material-symbols-outlined text-[18px]">
                      schedule
                    </span>
                  </div>
                  <div className="flex flex-col min-w-0">
                    <span className="font-label-sm text-label-sm text-outline">
                      Horaire
                    </span>
                    <span className="font-title-md text-title-md text-primary font-bold">
                      {slot.startTime} - {slot.endTime}
                    </span>
                    <span className="font-label-sm text-label-sm text-on-surface-variant mt-0.5">
                      Fuseau : {slot.timezone}
                    </span>
                  </div>
                </div>
              </div>
            </div>
          </aside>
        </div>
      </div>
    </div>
  );
};
