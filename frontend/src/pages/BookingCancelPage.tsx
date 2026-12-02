import React, { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { cancelBooking, isApiError } from '../services/api';
import { BookingDetailsResponse } from '../types/api';
import { formatFrenchFullDate } from '../utils/dateUtils';

interface BookingCancelLocationState {
  booking?: BookingDetailsResponse;
  confirmationCode?: string;
}

export const BookingCancelPage: React.FC = () => {
  const location = useLocation();
  const navigate = useNavigate();
  const state = (location.state as BookingCancelLocationState | null) ?? null;

  const [submitting, setSubmitting] = useState(false);
  const [cancelled, setCancelled] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!state?.booking || !state?.confirmationCode) {
    return <Navigate to="/booking/lookup" replace />;
  }

  const { booking, confirmationCode } = state;

  const handleConfirmCancel = async () => {
    if (submitting) return;
    setSubmitting(true);
    setError(null);
    try {
      await cancelBooking({ confirmationCode });
      setCancelled(true);
    } catch (err) {
      setError(
        isApiError(err)
          ? err.userMessage
          : 'Erreur lors de l’annulation du rendez-vous.'
      );
    } finally {
      setSubmitting(false);
    }
  };

  if (cancelled) {
    return (
      <div className="w-full max-w-[720px] mx-auto px-6 py-16">
        <div
          role="status"
          aria-live="polite"
          className="bg-surface-container-lowest rounded-2xl p-8 sm:p-10 shadow-md text-center space-y-5"
        >
          <div className="w-16 h-16 rounded-full bg-tertiary-fixed text-on-tertiary-fixed flex items-center justify-center mx-auto">
            <span className="material-symbols-outlined text-[36px]">
              check_circle
            </span>
          </div>
          <h1 className="font-headline-md text-headline-md text-primary font-bold">
            Votre rendez-vous a été annulé
          </h1>
          <p className="font-body-md text-body-md text-on-surface-variant">
            Le créneau du {formatFrenchFullDate(booking.date)} ({booking.startTime} – {booking.endTime}) pour {booking.serviceName} a bien été libéré.
          </p>
          <div className="pt-2 flex flex-wrap justify-center gap-3">
            <Link
              to="/"
              className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-primary text-on-primary hover:bg-secondary font-label-md text-label-md"
            >
              <span className="material-symbols-outlined text-[18px]">home</span>
              <span>Retour à l&apos;accueil</span>
            </Link>
            <Link
              to="/services"
              className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md"
            >
              <span>Prendre un nouveau rendez-vous</span>
            </Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="w-full max-w-[720px] mx-auto px-6 py-12">
      <div className="bg-surface-container-lowest rounded-2xl p-6 sm:p-8 shadow-md space-y-6">
        <div className="space-y-2">
          <h1 className="font-headline-md text-headline-md text-primary font-bold">
            Confirmation d&apos;annulation
          </h1>
          <p className="font-body-md text-body-md text-on-surface-variant">
            Voulez-vous vraiment annuler ce rendez-vous ?
          </p>
        </div>

        <div className="p-5 rounded-xl bg-surface-container-low space-y-2.5 font-body-md text-body-md">
          <div className="flex justify-between gap-2">
            <span className="text-on-surface-variant">Service :</span>
            <span className="font-semibold text-on-surface text-right">
              {booking.serviceName}
            </span>
          </div>
          <div className="flex justify-between gap-2">
            <span className="text-on-surface-variant">Date :</span>
            <span className="font-semibold text-on-surface">
              {formatFrenchFullDate(booking.date)}
            </span>
          </div>
          <div className="flex justify-between gap-2">
            <span className="text-on-surface-variant">Horaire :</span>
            <span className="font-semibold text-secondary">
              {booking.startTime} - {booking.endTime}
            </span>
          </div>
        </div>

        {error && (
          <div
            role="alert"
            className="p-4 rounded-xl bg-error-container text-on-error-container font-body-md text-body-md flex items-center gap-2.5"
          >
            <span className="material-symbols-outlined text-[20px]">error</span>
            <span>{error}</span>
          </div>
        )}

        <div className="flex flex-col-reverse sm:flex-row justify-end gap-3 pt-2">
          <button
            type="button"
            disabled={submitting}
            onClick={() => navigate('/booking/lookup')}
            className="h-11 px-5 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md cursor-pointer"
          >
            Garder mon rendez-vous
          </button>
          <button
            type="button"
            disabled={submitting}
            onClick={() => void handleConfirmCancel()}
            className="h-11 px-5 rounded-xl bg-error text-on-error hover:opacity-90 disabled:opacity-60 font-label-md text-label-md cursor-pointer"
          >
            {submitting ? 'Annulation en cours...' : "Confirmer l'annulation"}
          </button>
        </div>
      </div>
    </div>
  );
};
