import React, { useEffect, useRef, useState } from 'react';
import { cancelBooking, isApiError, lookupBooking } from '../services/api';
import { BookingDetailsResponse } from '../types/api';
import { formatFrenchFullDate } from '../utils/dateUtils';

interface BookingLookupModalProps {
  isOpen: boolean;
  initialCode?: string;
  onClose: () => void;
}

const FOCUSABLE_SELECTOR =
  'button:not([disabled]), [href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

export const BookingLookupModal: React.FC<BookingLookupModalProps> = ({
  isOpen,
  initialCode = '',
  onClose,
}) => {
  const [code, setCode] = useState(initialCode);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [booking, setBooking] = useState<BookingDetailsResponse | null>(null);
  const [confirmingCancel, setConfirmingCancel] = useState(false);
  const [cancelling, setCancelling] = useState(false);
  const [cancelSuccess, setCancelSuccess] = useState(false);

  const dialogRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);

  const handleLookup = async (codeToSearch: string) => {
    setLoading(true);
    setError(null);
    setConfirmingCancel(false);
    setCancelSuccess(false);
    try {
      const res = await lookupBooking({ confirmationCode: codeToSearch });
      setBooking(res);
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

  useEffect(() => {
    if (!isOpen) return;

    previousFocusRef.current =
      document.activeElement instanceof HTMLElement
        ? document.activeElement
        : null;

    setCode(initialCode);
    setError(null);
    setBooking(null);
    setConfirmingCancel(false);
    setCancelSuccess(false);

    if (initialCode.trim().length > 0) {
      void handleLookup(initialCode.trim());
    }

    const focusTimer = setTimeout(() => {
      inputRef.current?.focus();
    }, 0);

    return () => {
      clearTimeout(focusTimer);
      previousFocusRef.current?.focus();
    };
  }, [isOpen, initialCode]);

  useEffect(() => {
    if (!isOpen) return;

    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        onClose();
        return;
      }

      if (e.key === 'Tab' && dialogRef.current) {
        const focusable = Array.from(
          dialogRef.current.querySelectorAll<HTMLElement>(FOCUSABLE_SELECTOR)
        );
        if (focusable.length === 0) return;

        const first = focusable[0];
        const last = focusable[focusable.length - 1];
        if (e.shiftKey && document.activeElement === first) {
          e.preventDefault();
          last.focus();
        } else if (!e.shiftKey && document.activeElement === last) {
          e.preventDefault();
          first.focus();
        }
      }
    };

    document.addEventListener('keydown', handleKeyDown);
    return () => {
      document.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, onClose]);

  if (!isOpen) return null;

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = code.trim();
    if (!trimmed) {
      setError('Veuillez saisir votre code de confirmation.');
      return;
    }
    void handleLookup(trimmed);
  };

  const handleConfirmCancel = async () => {
    const trimmed = code.trim();
    if (!trimmed || cancelling) return;
    setCancelling(true);
    setError(null);
    try {
      await cancelBooking({ confirmationCode: trimmed });
      setBooking((prev) =>
        prev ? { ...prev, status: 'CANCELLED' } : prev
      );
      setConfirmingCancel(false);
      setCancelSuccess(true);
    } catch (err) {
      setConfirmingCancel(false);
      setError(
        isApiError(err)
          ? err.userMessage
          : 'Erreur lors de l’annulation du rendez-vous.'
      );
    } finally {
      setCancelling(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-on-surface/50 backdrop-blur-sm p-4"
      onClick={(e) => {
        if (e.target === e.currentTarget) {
          onClose();
        }
      }}
    >
      <div
        ref={dialogRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby="lookup-modal-title"
        className="bg-surface-container-lowest rounded-2xl max-w-lg w-full p-6 sm:p-8 shadow-2xl relative"
      >
        <button
          type="button"
          onClick={onClose}
          aria-label="Fermer"
          className="absolute top-5 right-5 w-9 h-9 rounded-full bg-surface-container-low hover:bg-surface-container-high flex items-center justify-center text-on-surface-variant transition-colors cursor-pointer"
        >
          <span className="material-symbols-outlined text-[20px]">close</span>
        </button>

        <div className="flex items-center gap-3 mb-4 pr-10">
          <div className="w-11 h-11 rounded-xl bg-surface-container-high text-primary flex items-center justify-center shrink-0">
            <span className="material-symbols-outlined text-[24px]">
              manage_search
            </span>
          </div>
          <div>
            <h2
              id="lookup-modal-title"
              className="font-title-md text-title-md text-primary font-bold"
            >
              Consulter ou annuler mon rendez-vous
            </h2>
            <p className="font-label-sm text-label-sm text-on-surface-variant">
              Portail de réservation de rendez-vous
            </p>
          </div>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4" noValidate>
          <div>
            <label
              htmlFor="modal-booking-code"
              className="block font-label-md text-label-md text-on-surface font-semibold mb-1.5"
            >
              Code de confirmation
            </label>
            <div className="flex flex-col sm:flex-row gap-2">
              <input
                ref={inputRef}
                id="modal-booking-code"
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
                className="h-12 px-5 rounded-xl bg-primary hover:bg-secondary disabled:opacity-60 text-on-primary font-label-md text-label-md transition-colors flex items-center justify-center gap-2 shrink-0 cursor-pointer"
              >
                <span className="material-symbols-outlined text-[18px]">
                  search
                </span>
                <span>{loading ? 'Recherche...' : 'Rechercher'}</span>
              </button>
            </div>
            <p className="font-label-sm text-label-sm text-on-surface-variant mt-1.5">
              Utilisez le code remis lors de la confirmation de votre rendez-vous.
            </p>
          </div>
        </form>

        {error && (
          <div
            role="alert"
            className="mt-4 p-4 rounded-xl bg-error-container text-on-error-container font-body-md text-body-md flex items-center gap-2.5"
          >
            <span className="material-symbols-outlined text-[20px]">error</span>
            <span>{error}</span>
          </div>
        )}

        {cancelSuccess && (
          <div
            role="status"
            aria-live="polite"
            className="mt-4 p-4 rounded-xl bg-tertiary-fixed text-on-tertiary-fixed font-body-md text-body-md flex items-center gap-2.5 font-semibold"
          >
            <span className="material-symbols-outlined text-[20px]">
              check_circle
            </span>
            <span>Votre rendez-vous a été annulé</span>
          </div>
        )}

        {booking && (
          <div className="mt-6 p-5 rounded-xl bg-surface-container-low space-y-4">
            <div className="flex items-center justify-between border-b border-surface-container-high pb-3 gap-3">
              <h3 className="font-title-md text-title-md text-primary font-bold">
                Détails du rendez-vous
              </h3>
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

            <div className="space-y-2 font-body-md text-body-md">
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

            {booking.status === 'CONFIRMED' && !confirmingCancel && (
              <div className="pt-3 border-t border-surface-container-high flex justify-end">
                <button
                  type="button"
                  onClick={() => setConfirmingCancel(true)}
                  className="h-10 px-4 rounded-lg bg-error text-on-error hover:opacity-90 font-label-md text-label-md flex items-center gap-2 transition-all cursor-pointer"
                >
                  <span className="material-symbols-outlined text-[18px]">
                    cancel
                  </span>
                  <span>Annuler ce rendez-vous</span>
                </button>
              </div>
            )}

            {booking.status === 'CONFIRMED' && confirmingCancel && (
              <div className="pt-3 border-t border-surface-container-high space-y-3">
                <p className="font-label-md text-label-md text-on-surface font-semibold">
                  Voulez-vous vraiment annuler ce rendez-vous ?
                </p>
                <div className="flex flex-wrap justify-end gap-2">
                  <button
                    type="button"
                    disabled={cancelling}
                    onClick={() => setConfirmingCancel(false)}
                    className="h-10 px-4 rounded-lg bg-surface-container-high hover:bg-surface-container-highest text-on-surface font-label-md text-label-md cursor-pointer"
                  >
                    Garder mon rendez-vous
                  </button>
                  <button
                    type="button"
                    disabled={cancelling}
                    onClick={() => void handleConfirmCancel()}
                    className="h-10 px-4 rounded-lg bg-error text-on-error hover:opacity-90 disabled:opacity-60 font-label-md text-label-md cursor-pointer"
                  >
                    {cancelling
                      ? 'Annulation en cours...'
                      : "Confirmer l'annulation"}
                  </button>
                </div>
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
};
