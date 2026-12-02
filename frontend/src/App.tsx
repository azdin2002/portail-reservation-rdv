import React, { useEffect, useState } from 'react';
import { Navigate, Outlet, Route, Routes, useLocation } from 'react-router-dom';
import { Header } from './components/Header';
import { Footer } from './components/Footer';
import { BookingLookupModal } from './components/BookingLookupModal';
import { ProtectedRoute } from './components/ProtectedRoute';
import { AdminLayout } from './components/AdminLayout';
import { AuthProvider } from './contexts/AuthContext';
import { WelcomePage } from './pages/WelcomePage';
import { ServicesPage } from './pages/ServicesPage';
import { SelectSlotPage } from './pages/SelectSlotPage';
import {
  BookingFormPage,
  ConfirmedBookingDetails,
} from './pages/BookingFormPage';
import { ConfirmationPage } from './pages/ConfirmationPage';
import { BookingLookupPage } from './pages/BookingLookupPage';
import { BookingCancelPage } from './pages/BookingCancelPage';
import { NotFoundPage } from './pages/NotFoundPage';
import { AdminLoginPage } from './pages/admin/AdminLoginPage';
import { AdminDashboardPage } from './pages/admin/AdminDashboardPage';
import { AdminServicesPage } from './pages/admin/AdminServicesPage';
import { AdminServiceFormPage } from './pages/admin/AdminServiceFormPage';
import { AdminSlotsPage } from './pages/admin/AdminSlotsPage';
import { AdminSlotFormPage } from './pages/admin/AdminSlotFormPage';

const PublicLayout: React.FC<{
  onOpenLookupModal: (initialCode?: string) => void;
}> = ({ onOpenLookupModal }) => (
  <div className="min-h-screen flex flex-col bg-background font-body-md text-on-surface antialiased">
    <Header onOpenLookupModal={onOpenLookupModal} />

    <main className="w-full pt-20 bg-background flex-1">
      <Outlet />
    </main>

    <Footer />
  </div>
);

export const App: React.FC = () => {
  const location = useLocation();

  const [confirmedDetails, setConfirmedDetails] =
    useState<ConfirmedBookingDetails | null>(null);
  const [lookupModalOpen, setLookupModalOpen] = useState(false);
  const [lookupInitialCode, setLookupInitialCode] = useState('');

  useEffect(() => {
    if (!location.hash) {
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  }, [location.pathname, location.hash]);

  const handleOpenLookupModal = (initialCode = '') => {
    setLookupInitialCode(initialCode);
    setLookupModalOpen(true);
  };

  return (
    <AuthProvider>
      <Routes>
        <Route
          element={<PublicLayout onOpenLookupModal={handleOpenLookupModal} />}
        >
          <Route
            path="/"
            element={
              <WelcomePage
                onSearchCode={(code) => handleOpenLookupModal(code)}
              />
            }
          />
          <Route path="/services" element={<ServicesPage />} />
          <Route
            path="/services/:serviceId/slots"
            element={<SelectSlotPage />}
          />
          <Route
            path="/booking/:slotId"
            element={
              <BookingFormPage
                onBookingSuccess={(details) => setConfirmedDetails(details)}
              />
            }
          />
          <Route
            path="/booking/confirmation"
            element={
              <ConfirmationPage
                confirmedDetails={confirmedDetails}
                onOpenLookupModal={handleOpenLookupModal}
              />
            }
          />
          <Route path="/booking/lookup" element={<BookingLookupPage />} />
          <Route path="/booking/cancel" element={<BookingCancelPage />} />
          <Route path="/admin/login" element={<AdminLoginPage />} />
          <Route path="/not-found" element={<NotFoundPage />} />
        </Route>

        <Route path="/admin" element={<ProtectedRoute />}>
          <Route element={<AdminLayout />}>
            <Route index element={<AdminDashboardPage />} />
            <Route path="services" element={<AdminServicesPage />} />
            <Route path="services/new" element={<AdminServiceFormPage />} />
            <Route path="services/:id/edit" element={<AdminServiceFormPage />} />
            <Route path="services/:id/slots" element={<AdminSlotsPage />} />
            <Route path="slots/new" element={<AdminSlotFormPage />} />
            <Route path="slots/:id/edit" element={<AdminSlotFormPage />} />
          </Route>
        </Route>

        <Route path="*" element={<Navigate to="/not-found" replace />} />
      </Routes>

      <BookingLookupModal
        isOpen={lookupModalOpen}
        initialCode={lookupInitialCode}
        onClose={() => setLookupModalOpen(false)}
      />
    </AuthProvider>
  );
};

export default App;
