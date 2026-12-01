import React from 'react';
import { Link } from 'react-router-dom';

export const NotFoundPage: React.FC = () => {
  return (
    <div className="w-full max-w-[720px] mx-auto px-6 py-20 text-center">
      <div className="bg-surface-container-lowest rounded-2xl p-10 shadow-md space-y-5">
        <div className="w-16 h-16 rounded-2xl bg-surface-container-high text-primary flex items-center justify-center mx-auto">
          <span className="material-symbols-outlined text-[36px]">
            search_off
          </span>
        </div>
        <h1 className="font-headline-md text-headline-md text-primary font-bold">
          Page introuvable
        </h1>
        <p className="font-body-md text-body-md text-on-surface-variant">
          La page demandée n&apos;existe pas ou a été déplacée.
        </p>
        <div className="flex flex-wrap items-center justify-center gap-3 pt-2">
          <Link
            to="/"
            className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-primary text-on-primary hover:bg-secondary transition-colors font-label-md text-label-md"
          >
            <span className="material-symbols-outlined text-[18px]">home</span>
            <span>Retour à l&apos;accueil</span>
          </Link>
          <Link
            to="/services"
            className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface transition-colors font-label-md text-label-md"
          >
            <span>Voir les services</span>
          </Link>
        </div>
      </div>
    </div>
  );
};
