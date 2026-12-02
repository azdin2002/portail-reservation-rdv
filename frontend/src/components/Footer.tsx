import React from 'react';
import { Link } from 'react-router-dom';

export const Footer: React.FC = () => {
  return (
    <footer className="w-full bg-surface-container-low text-on-surface py-12">
      <div className="max-w-[1400px] mx-auto px-6 lg:px-12">
        <div className="grid grid-cols-1 md:grid-cols-3 gap-8 pb-10">
          <div className="space-y-3">
            <div className="flex items-center gap-3">
              <div className="w-9 h-9 rounded bg-primary flex items-center justify-center text-on-primary">
                <span className="material-symbols-outlined text-[20px]">
                  calendar_month
                </span>
              </div>
              <div className="flex flex-col">
                <span className="font-title-md text-title-md text-primary font-bold">
                  Portail RDV
                </span>
                <span className="font-label-sm text-label-sm text-on-surface-variant">
                  Faculté Polydisciplinaire de Larache
                </span>
              </div>
            </div>
            <p className="font-body-md text-body-md text-on-surface-variant leading-relaxed">
              Plateforme de prise, de consultation et d&apos;annulation de rendez-vous en ligne sans création de compte préalable.
            </p>
          </div>

          <div className="space-y-3">
            <h3 className="font-title-md text-title-md text-primary font-semibold">
              Navigation rapide
            </h3>
            <ul className="space-y-2 font-body-md text-body-md text-on-surface-variant">
              <li>
                <Link to="/" className="hover:text-primary transition-colors">
                  Accueil
                </Link>
              </li>
              <li>
                <Link
                  to="/services"
                  className="hover:text-primary transition-colors"
                >
                  Services disponibles
                </Link>
              </li>
              <li>
                <Link
                  to="/admin"
                  className="hover:text-primary transition-colors"
                >
                  Espace administration
                </Link>
              </li>
            </ul>
          </div>

          <div className="space-y-3">
            <h3 className="font-title-md text-title-md text-primary font-semibold">
              Gestion de réservation
            </h3>
            <p className="font-body-md text-body-md text-on-surface-variant leading-relaxed">
              Un code de confirmation unique est remis une seule fois lors de la validation du rendez-vous. Conservez-le pour consulter ou annuler votre créneau.
            </p>
          </div>
        </div>

        <div className="pt-6 border-t border-surface-container-high flex flex-col sm:flex-row items-center justify-between gap-4 font-label-sm text-label-sm text-on-surface-variant">
          <p>Portail de réservation de rendez-vous — Groupe 1, DevOps II (FPL Larache)</p>
          <span>Horaires affichés dans le fuseau horaire du service</span>
        </div>
      </div>
    </footer>
  );
};
