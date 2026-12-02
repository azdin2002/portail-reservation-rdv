import React from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../contexts/AuthContext';

export const AdminDashboardPage: React.FC = () => {
  const { user } = useAuth();

  return (
    <div className="space-y-8">
      <section className="bg-surface-container-lowest rounded-2xl p-6 sm:p-8 shadow-sm space-y-2">
        <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-surface-container-high text-primary font-label-sm text-label-sm">
          <span className="material-symbols-outlined text-[16px] text-secondary">
            verified_user
          </span>
          <span>Session administrateur active</span>
        </div>
        <h1 className="font-headline-md text-headline-md text-primary font-bold">
          Tableau de bord administrateur
        </h1>
        <p className="font-body-md text-body-md text-on-surface-variant">
          Bienvenue{user?.username ? `, ${user.username}` : ''}. Gérez les
          services proposés et leurs créneaux de rendez-vous depuis cet espace.
        </p>
      </section>

      <section className="grid grid-cols-1 md:grid-cols-2 gap-6">
        <article className="bg-surface-container-lowest rounded-2xl p-6 shadow-sm flex flex-col justify-between gap-5">
          <div className="space-y-2">
            <div className="w-11 h-11 rounded-xl bg-surface-container text-secondary flex items-center justify-center">
              <span className="material-symbols-outlined text-[24px]">
                category
              </span>
            </div>
            <h2 className="font-title-md text-title-md text-primary font-bold">
              Services
            </h2>
            <p className="font-body-md text-body-md text-on-surface-variant">
              Consultez la liste des services actifs et inactifs, créez-en de
              nouveaux ou modifiez leurs paramètres.
            </p>
          </div>
          <div>
            <Link
              to="/admin/services"
              className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-primary hover:bg-secondary text-on-primary font-label-md text-label-md transition-colors"
            >
              <span>Gérer les services</span>
              <span className="material-symbols-outlined text-[18px]">
                arrow_forward
              </span>
            </Link>
          </div>
        </article>

        <article className="bg-surface-container-lowest rounded-2xl p-6 shadow-sm flex flex-col justify-between gap-5">
          <div className="space-y-2">
            <div className="w-11 h-11 rounded-xl bg-surface-container text-secondary flex items-center justify-center">
              <span className="material-symbols-outlined text-[24px]">
                calendar_today
              </span>
            </div>
            <h2 className="font-title-md text-title-md text-primary font-bold">
              Créneaux horaires
            </h2>
            <p className="font-body-md text-body-md text-on-surface-variant">
              Sélectionnez un service pour consulter ses créneaux (libres,
              réservés ou désactivés) par date.
            </p>
          </div>
          <div>
            <Link
              to="/admin/services"
              className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md transition-colors"
            >
              <span>Gérer les créneaux</span>
              <span className="material-symbols-outlined text-[18px]">
                arrow_forward
              </span>
            </Link>
          </div>
        </article>
      </section>

      <section className="bg-surface-container-lowest rounded-2xl p-6 shadow-sm space-y-4">
        <h2 className="font-title-md text-title-md text-primary font-bold">
          Actions rapides
        </h2>
        <div className="flex flex-wrap gap-3">
          <Link
            to="/admin/services/new"
            className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md transition-colors"
          >
            <span className="material-symbols-outlined text-[18px] text-secondary">
              add_circle
            </span>
            <span>Créer un service</span>
          </Link>
          <Link
            to="/admin/slots/new"
            className="inline-flex items-center gap-2 h-11 px-5 rounded-xl bg-surface-container-low hover:bg-surface-container text-on-surface font-label-md text-label-md transition-colors"
          >
            <span className="material-symbols-outlined text-[18px] text-secondary">
              more_time
            </span>
            <span>Créer un créneau</span>
          </Link>
        </div>
      </section>
    </div>
  );
};
