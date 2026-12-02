import React from 'react';
import { Link, useLocation } from 'react-router-dom';

interface HeaderProps {
  onOpenLookupModal: (initialCode?: string) => void;
}

export const Header: React.FC<HeaderProps> = ({ onOpenLookupModal }) => {
  const location = useLocation();

  const isHome = location.pathname === '/';
  const isServicesOrBooking =
    location.pathname.startsWith('/services') ||
    location.pathname.startsWith('/booking');

  return (
    <header className="fixed top-0 left-0 right-0 w-full z-50 bg-surface-container-lowest/90 backdrop-blur-xl shadow-[0_1px_8px_rgba(0,0,0,0.04)]">
      <div className="h-20 max-w-[1400px] mx-auto px-4 sm:px-6 lg:px-12 flex items-center justify-between gap-4">
        <Link to="/" className="flex items-center gap-3 shrink-0">
          <div className="w-10 h-10 rounded-lg bg-primary-container flex items-center justify-center text-on-primary shadow-sm">
            <span className="material-symbols-outlined text-[22px]">
              calendar_month
            </span>
          </div>
          <div className="flex flex-col">
            <span className="font-title-md text-title-md text-primary leading-tight tracking-tight">
              Portail RDV
            </span>
            <span className="hidden sm:block font-label-sm text-label-sm text-on-surface-variant">
              Réservation de rendez-vous en ligne
            </span>
          </div>
        </Link>

        <nav
          aria-label="Navigation principale"
          className="hidden md:flex items-center gap-1.5 p-1 bg-surface-container-low rounded-xl"
        >
          <Link
            to="/"
            aria-current={isHome ? 'page' : undefined}
            className={
              isHome
                ? 'px-3.5 py-2 transition-all bg-primary text-on-primary font-label-md text-label-md rounded-lg'
                : 'px-3.5 py-2 font-label-md text-label-md text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface transition-all rounded-lg'
            }
          >
            Accueil
          </Link>
          <Link
            to="/services"
            aria-current={isServicesOrBooking ? 'page' : undefined}
            className={
              isServicesOrBooking
                ? 'px-3.5 py-2 transition-all bg-primary text-on-primary font-label-md text-label-md rounded-lg'
                : 'px-3.5 py-2 font-label-md text-label-md text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface transition-all rounded-lg'
            }
          >
            Prendre rendez-vous
          </Link>
          <button
            type="button"
            onClick={() => onOpenLookupModal()}
            className="px-3.5 py-2 font-label-md text-label-md text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface transition-all rounded-lg cursor-pointer"
          >
            Consulter / annuler
          </button>
          <Link
            to="/admin"
            className="px-3.5 py-2 font-label-md text-label-md text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface transition-all rounded-lg"
          >
            Administration
          </Link>
        </nav>

        <div className="flex items-center gap-2 sm:gap-3 shrink-0">
          <button
            type="button"
            onClick={() => onOpenLookupModal()}
            className="md:hidden inline-flex items-center gap-1.5 h-10 px-3 rounded-lg bg-surface-container-low text-on-surface font-label-sm text-label-sm cursor-pointer"
          >
            <span className="material-symbols-outlined text-[18px] text-secondary">
              search
            </span>
            <span>Mon RDV</span>
          </button>
          <Link
            to="/services"
            className="inline-flex items-center gap-2 h-10 sm:h-11 px-3.5 sm:px-4 rounded-lg bg-primary text-on-primary hover:bg-secondary transition-colors font-label-md text-label-md"
          >
            <span className="material-symbols-outlined text-[18px]">
              event_available
            </span>
            <span>Prendre un rendez-vous</span>
          </Link>
        </div>
      </div>
    </header>
  );
};
