import React, { useEffect, useState } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { Header } from './components/Header';
import { Footer } from './components/Footer';
import { BookingLookupModal } from './components/BookingLookupModal';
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
    <div className="min-h-screen flex flex-col bg-background font-body-md text-on-surface antialiased">
      <Header onOpenLookupModal={handleOpenLookupModal} />

      <main className="w-full pt-20 bg-background flex-1">
        <Routes>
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
          <Route path="/not-found" element={<NotFoundPage />} />
          <Route path="*" element={<Navigate to="/not-found" replace />} />
        </Routes>
      </main>

      <Footer />

      <BookingLookupModal
        isOpen={lookupModalOpen}
        initialCode={lookupInitialCode}
        onClose={() => setLookupModalOpen(false)}
      />
    </div>
  );
};

export default App;
