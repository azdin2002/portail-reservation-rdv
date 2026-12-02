import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { isApiError, lookupBooking } from '../services/api';
import { BookingDetailsResponse } from '../types/api';
import { formatFrenchFullDate } from '../utils/dateUtils';

export const BookingLookupPage: React.FC = () => {
  const navigate = useNavigate();
  const [code, setCode] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [booking, setBooking] = useState<BookingDetailsResponse | null>(null);
  const [searchedCode, setSearchedCode] = useState('');

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = code.trim();
    if (!trimmed) {
      setError('Veuillez saisir votre code de confirmation.');
      setBooking(null);
      return;
    }

    setLoading(true);
    setError(null);
    try {
      const result = await lookupBooking({ confirmationCode: trimmed });
      setBooking(result);
      setSearchedCode(trimmed);
    } catch (err) {
      setBooking(null);
      setError(
        isApiError(err)
          ? err.userMessage
          : 'Impossible de retrouver cette réservation.'
      );
    } finally {
      setLoading(false);
    }
  };

  const handleProceedCancel = () => {
    if (!booking || !searchedCode) return;
    navigate('/booking/cancel', {
      state: {
        booking,
        confirmationCode: searchedCode,
      },
    });
  };

  return (
    <div className="w-full max-w-[760px] mx-auto px-6 py-12 space-y-6">
      <div className="flex items-center justify-between gap-4">
        <div>
          <h1 className="font-headline-md text-headline-md text-primary font-bold">
            Consulter mon rendez-vous
          </h1>
          <p className="font-body-md text-body-md text-on-surface-variant mt-1">
            Le code de confirmation est nécessaire pour accéder aux détails de votre réservation.
          </p>
        </div>
        <Link
          to="/"
          className="h-10 px-4 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md inline-flex items-center gap-2 shrink-0"
        >
          <span className="material-symbols-outlined text-[18px]">home</span>
          <span>Accueil</span>
        </Link>
      </div>

      <div className="bg-surface-container-lowest rounded-2xl p-6 sm:p-8 shadow-md space-y-5">
        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <div className="space-y-2">
            <label
              htmlFor="lookup-page-code"
              className="block font-label-md text-label-md text-on-surface font-semibold"
            >
              Code de confirmation
            </label>
            <div className="flex flex-col sm:flex-row gap-3">
              <input
                id="lookup-page-code"
                type="text"
                maxLength={64}
                value={code}
                onChange={(e) => setCode(e.target.value)}
                placeholder="Saisissez votre code de confirmation"
                className="flex-1 h-12 px-4 rounded-xl bg-surface-container-low text-on-surface font-mono font-body-md text-body-md focus:bg-surface-container-lowest focus:outline-none focus:ring-2 focus:ring-secondary/40"
                required
              />
              <button
                type="submit"
                disabled={loading}
                className="h-12 px-6 rounded-xl bg-primary hover:bg-secondary disabled:opacity-60 text-on-primary font-label-md text-label-md transition-colors flex items-center justify-center gap-2 shrink-0 cursor-pointer"
              >
                <span className="material-symbols-outlined text-[18px]">
                  search
                </span>
                <span>{loading ? 'Recherche...' : 'Rechercher'}</span>
              </button>
            </div>
          </div>
        </form>

        {error && (
          <div
            role="alert"
            className="p-4 rounded-xl bg-error-container text-on-error-container font-body-md text-body-md flex items-center gap-2.5"
          >
            <span className="material-symbols-outlined text-[20px]">error</span>
            <span>{error}</span>
          </div>
        )}

        {booking && (
          <div className="p-6 rounded-xl bg-surface-container-low space-y-4">
            <div className="flex items-center justify-between border-b border-surface-container-high pb-3 gap-3">
              <h2 className="font-title-md text-title-md text-primary font-bold">
                Détails du rendez-vous
              </h2>
              <span
                className={
                  booking.status === 'CONFIRMED'
                    ? 'px-3 py-1 rounded-full bg-tertiary-fixed text-on-tertiary-fixed font-label-sm text-label-sm font-bold'
                    : 'px-3 py-1 rounded-full bg-error-container text-on-error-container font-label-sm text-label-sm font-bold'
                }
              >
                {booking.status === 'CONFIRMED' ? 'CONFIRMÉ' : 'ANNULÉ'}
              </span>
            </div>

            <div className="space-y-2.5 font-body-md text-body-md">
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

            {booking.status === 'CONFIRMED' && (
              <div className="pt-3 border-t border-surface-container-high flex justify-end">
                <button
                  type="button"
                  onClick={handleProceedCancel}
                  className="h-11 px-5 rounded-xl bg-error text-on-error hover:opacity-90 font-label-md text-label-md flex items-center gap-2 cursor-pointer"
                >
                  <span className="material-symbols-outlined text-[18px]">
                    cancel
                  </span>
                  <span>Annuler ce rendez-vous</span>
                </button>
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
};
