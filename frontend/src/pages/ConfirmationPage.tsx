import React, { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { ConfirmedBookingDetails } from './BookingFormPage';
import { BookingCreatedResponse } from '../types/api';
import { formatFrenchFullDate } from '../utils/dateUtils';

interface ConfirmationLocationState {
  booking?: BookingCreatedResponse;
  name?: string;
  email?: string;
}

interface ConfirmationPageProps {
  confirmedDetails: ConfirmedBookingDetails | null;
  onOpenLookupModal: (code?: string) => void;
}

export const ConfirmationPage: React.FC<ConfirmationPageProps> = ({
  confirmedDetails,
  onOpenLookupModal,
}) => {
  const location = useLocation();
  const locationState =
    (location.state as ConfirmationLocationState | null) ?? null;

  const [copied, setCopied] = useState(false);
  const [copyFallbackNotice, setCopyFallbackNotice] = useState(false);

  const booking = confirmedDetails?.booking ?? locationState?.booking ?? null;
  const serviceName =
    confirmedDetails?.serviceName ?? booking?.serviceName ?? 'Service réservé';
  const date = confirmedDetails?.date ?? booking?.date ?? '';
  const startTime = confirmedDetails?.startTime ?? booking?.startTime ?? '';
  const endTime = confirmedDetails?.endTime ?? booking?.endTime ?? '';
  const patientName = confirmedDetails?.fullName ?? locationState?.name;
  const patientEmail = confirmedDetails?.email ?? locationState?.email;

  if (!booking || !booking.confirmationCode) {
    return (
      <div className="w-full max-w-[760px] mx-auto px-6 py-16">
        <div
          role="status"
          className="bg-surface-container-lowest rounded-2xl p-8 sm:p-10 shadow-md text-center space-y-5"
        >
          <div className="w-16 h-16 rounded-2xl bg-surface-container-high text-primary flex items-center justify-center mx-auto">
            <span className="material-symbols-outlined text-[34px]">
              info
            </span>
          </div>
          <h1 className="font-headline-md text-headline-md text-primary font-bold">
            Confirmation non disponible
          </h1>
          <p className="font-body-md text-body-md text-on-surface-variant max-w-md mx-auto">
            Le code de confirmation n&apos;est affiché qu&apos;une seule fois juste après la réservation et n&apos;est plus accessible après rechargement.
          </p>
          <div className="flex flex-wrap items-center justify-center gap-3 pt-2">
            <Link
              to="/booking/lookup"
              className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-primary text-on-primary hover:bg-secondary transition-colors font-label-md text-label-md"
            >
              <span className="material-symbols-outlined text-[18px]">
                search
              </span>
              <span>Consulter ma réservation</span>
            </Link>
            <Link
              to="/services"
              className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface transition-colors font-label-md text-label-md"
            >
              <span>Prendre un rendez-vous</span>
            </Link>
          </div>
        </div>
      </div>
    );
  }

  const code = booking.confirmationCode;

  const handleCopyCode = async () => {
    setCopyFallbackNotice(false);
    if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
      try {
        await navigator.clipboard.writeText(code);
        setCopied(true);
        setTimeout(() => setCopied(false), 2800);
        return;
      } catch {
        // Fallback below
      }
    }
    setCopyFallbackNotice(true);
  };

  return (
    <div className="flex flex-col w-full">
      <div className="relative w-full overflow-hidden pb-20 pt-8">
        <div className="max-w-[900px] mx-auto px-6 w-full relative z-10 space-y-8">
          {/* Stepper */}
          <div className="bg-surface-container-lowest shadow-md rounded-xl p-6 sm:p-8 flex flex-col md:flex-row items-center justify-between gap-6">
            <div className="flex items-center gap-3 w-full md:w-auto">
              <div className="w-10 h-10 rounded-full bg-tertiary-container text-tertiary-fixed flex items-center justify-center shadow-sm">
                <span className="material-symbols-outlined text-[20px]">
                  check
                </span>
              </div>
              <div className="flex flex-col">
                <span className="font-label-sm text-label-sm text-on-surface-variant uppercase tracking-wider">
                  Étape 1
                </span>
                <span className="font-label-lg text-label-lg text-on-surface font-semibold">
                  Service &amp; Créneau
                </span>
              </div>
            </div>

            <div className="hidden md:block h-0.5 flex-1 mx-4 bg-tertiary-fixed-dim/60"></div>

            <div className="flex items-center gap-3 w-full md:w-auto">
              <div className="w-10 h-10 rounded-full bg-tertiary-container text-tertiary-fixed flex items-center justify-center shadow-sm">
                <span className="material-symbols-outlined text-[20px]">
                  check
                </span>
              </div>
              <div className="flex flex-col">
                <span className="font-label-sm text-label-sm text-on-surface-variant uppercase tracking-wider">
                  Étape 2
                </span>
                <span className="font-label-lg text-label-lg text-on-surface font-semibold">
                  Vos coordonnées
                </span>
              </div>
            </div>

            <div className="hidden md:block h-0.5 flex-1 mx-4 bg-tertiary-fixed-dim/60"></div>

            <div className="flex items-center gap-3 w-full md:w-auto">
              <div className="w-10 h-10 rounded-full bg-tertiary-container text-tertiary-fixed flex items-center justify-center shadow-sm ring-4 ring-tertiary-fixed/30">
                <span className="material-symbols-outlined text-[20px]">
                  done_all
                </span>
              </div>
              <div className="flex flex-col">
                <span className="font-label-sm text-label-sm text-tertiary-container font-bold uppercase tracking-wider">
                  Étape 3
                </span>
                <span className="font-label-lg text-label-lg text-primary font-bold">
                  Confirmation
                </span>
              </div>
            </div>
          </div>

          {/* Main confirmation card */}
          <div className="bg-surface-container-lowest shadow-xl rounded-xl p-8 sm:p-10 text-center relative overflow-hidden">
            <div className="flex justify-center mb-5">
              <div className="w-20 h-20 rounded-full bg-tertiary-container text-tertiary-fixed flex items-center justify-center shadow-lg">
                <span className="material-symbols-outlined text-[44px]">
                  check_circle
                </span>
              </div>
            </div>

            <h1 className="font-headline-lg text-headline-lg text-primary tracking-tight mb-3">
              Votre rendez-vous est confirmé
            </h1>
            <p className="font-body-lg text-body-lg text-on-surface-variant max-w-xl mx-auto">
              Votre réservation pour <strong className="text-on-surface">{serviceName}</strong> a bien été enregistrée.
            </p>

            <div className="mt-8 p-6 sm:p-8 rounded-xl bg-surface-container-low max-w-2xl mx-auto text-left space-y-4">
              <span className="font-label-sm text-label-sm text-primary uppercase font-bold tracking-widest block">
                Code de confirmation
              </span>

              <div className="bg-surface-container-lowest p-5 rounded-lg shadow-sm flex flex-col sm:flex-row items-center justify-between gap-4">
                <span
                  className="font-headline-md text-headline-md font-bold tracking-wider text-primary select-all font-mono break-all"
                  id="bookingCode"
                >
                  {code}
                </span>
                <button
                  type="button"
                  onClick={() => void handleCopyCode()}
                  className="h-11 px-5 rounded-lg bg-primary hover:bg-secondary text-on-primary transition-all flex items-center gap-2 font-label-md text-label-md shadow-sm shrink-0 cursor-pointer"
                  id="copyBtn"
                >
                  <span className="material-symbols-outlined text-[18px]">
                    {copied ? 'check' : 'content_copy'}
                  </span>
                  <span>{copied ? 'Copié !' : 'Copier le code'}</span>
                </button>
              </div>

              {copyFallbackNotice && (
                <p
                  role="status"
                  className="font-label-sm text-label-sm text-on-surface-variant"
                >
                  Copie automatique indisponible : sélectionnez le code ci-dessus pour le copier manuellement.
                </p>
              )}

              <div className="p-4 rounded-lg bg-surface-container-highest/60 flex items-start gap-3">
                <span className="material-symbols-outlined text-error text-[22px] shrink-0 mt-0.5">
                  warning
                </span>
                <div className="space-y-1">
                  <p className="font-label-md text-label-md text-on-surface font-bold">
                    Conservez ce code, il ne sera plus affiché.
                  </p>
                  <p className="font-body-md text-body-md text-on-surface-variant">
                    Il sera nécessaire pour consulter ou annuler votre réservation.
                  </p>
                </div>
              </div>
            </div>
          </div>

          {/* Summary */}
          <div className="bg-surface-container-lowest p-8 rounded-xl shadow-md space-y-4">
            <h2 className="font-title-md text-title-md text-primary font-bold pb-3 border-b border-surface-container">
              Récapitulatif du rendez-vous
            </h2>

            <div className="space-y-3 font-body-md text-body-md">
              <div className="flex items-start justify-between gap-4 py-2 border-b border-surface-container-low">
                <span className="text-on-surface-variant">Service</span>
                <span className="font-semibold text-on-surface text-right">
                  {serviceName}
                </span>
              </div>

              {date && (
                <div className="flex items-start justify-between gap-4 py-2 border-b border-surface-container-low">
                  <span className="text-on-surface-variant">Date</span>
                  <span className="font-semibold text-on-surface text-right">
                    {formatFrenchFullDate(date)}
                  </span>
                </div>
              )}

              {startTime && endTime && (
                <div className="flex items-start justify-between gap-4 py-2 border-b border-surface-container-low">
                  <span className="text-on-surface-variant">Horaire</span>
                  <span className="font-semibold text-on-surface">
                    {startTime} – {endTime}
                  </span>
                </div>
              )}

              {patientName && (
                <div className="flex items-start justify-between gap-4 py-2 border-b border-surface-container-low">
                  <span className="text-on-surface-variant">Nom</span>
                  <span className="font-semibold text-on-surface">
                    {patientName}
                  </span>
                </div>
              )}

              {patientEmail && (
                <div className="flex items-start justify-between gap-4 py-2">
                  <span className="text-on-surface-variant">Email</span>
                  <span className="font-medium text-on-surface">
                    {patientEmail}
                  </span>
                </div>
              )}
            </div>
          </div>

          {/* Actions */}
          <div className="bg-surface-container-lowest p-6 rounded-xl shadow-md flex flex-col sm:flex-row items-center justify-between gap-4">
            <Link
              to="/"
              className="w-full sm:w-auto h-11 px-5 rounded-lg bg-surface-container-low hover:bg-surface-container text-on-surface transition-colors flex items-center justify-center gap-2 font-label-md text-label-md"
            >
              <span className="material-symbols-outlined text-[18px]">home</span>
              <span>Retour à l&apos;accueil</span>
            </Link>

            <div className="flex flex-col sm:flex-row items-center gap-3 w-full sm:w-auto">
              <Link
                to="/booking/lookup"
                className="w-full sm:w-auto h-11 px-5 rounded-lg bg-primary text-on-primary hover:bg-secondary transition-colors flex items-center justify-center gap-2 font-label-md text-label-md"
              >
                <span className="material-symbols-outlined text-[18px]">
                  search
                </span>
                <span>Consulter ma réservation</span>
              </Link>
              <button
                type="button"
                onClick={() => onOpenLookupModal()}
                className="w-full sm:w-auto h-11 px-5 rounded-lg bg-surface-container-high hover:bg-surface-container-highest text-primary transition-colors flex items-center justify-center gap-2 font-label-md text-label-md cursor-pointer"
              >
                <span>Gérer / Annuler</span>
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
