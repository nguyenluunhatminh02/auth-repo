import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router-dom';
import { useEffect } from 'react';

import { AuthLayout } from '@/components/layouts/AuthLayout';
import { AppLayout } from '@/components/layouts/AppLayout';
import { ProtectedRoute } from '@/components/guards/ProtectedRoute';
import { GuestRoute } from '@/components/guards/GuestRoute';

import { LoginPage } from '@/pages/LoginPage';
import { RegisterPage } from '@/pages/RegisterPage';
import { MfaVerifyPage } from '@/pages/MfaVerifyPage';
import { ForgotPasswordPage } from '@/pages/ForgotPasswordPage';
import { ResetPasswordPage } from '@/pages/ResetPasswordPage';
import { DashboardPage } from '@/pages/DashboardPage';
import { DevicesPage } from '@/pages/DevicesPage';
import { SecurityPage } from '@/pages/SecurityPage';
import { ProfilePage } from '@/pages/ProfilePage';
import { OAuth2RedirectPage } from '@/pages/OAuth2RedirectPage';
import { EmailVerifyPage } from '@/pages/EmailVerifyPage';

// Ticket booking pages
import { EventsPage } from '@/pages/EventsPage';
import { EventDetailPage } from '@/pages/EventDetailPage';
import { CheckoutPage } from '@/pages/CheckoutPage';
import { QueuePage } from '@/pages/QueuePage';
import { MyTicketsPage } from '@/pages/MyTicketsPage';

// Admin pages
import AdminEventsPage from '@/pages/AdminEventsPage';

import { useAuthStore } from '@/stores/authStore';

function App() {
  const setLoading = useAuthStore((state) => state.setLoading);
  const accessToken = useAuthStore((state) => state.accessToken);

  useEffect(() => {
    // Check if we have a token in localStorage on initial load
    const token = localStorage.getItem('accessToken');
    if (!token && !accessToken) {
      setLoading(false);
    } else {
      setLoading(false);
    }
  }, [accessToken, setLoading]);

  return (
    <Router>
      <Routes>
        {/* Public routes with AuthLayout */}
        <Route element={<GuestRoute />}>
          <Route element={<AuthLayout />}>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/mfa-verify" element={<MfaVerifyPage />} />
            <Route path="/forgot-password" element={<ForgotPasswordPage />} />
            <Route path="/reset-password" element={<ResetPasswordPage />} />
          </Route>
        </Route>

        {/* Protected routes with AppLayout */}
        <Route element={<ProtectedRoute />}>
          <Route element={<AppLayout />}>
            <Route path="/dashboard" element={<DashboardPage />} />
            <Route path="/devices" element={<DevicesPage />} />
            <Route path="/security" element={<SecurityPage />} />
            <Route path="/profile" element={<ProfilePage />} />
            <Route path="/tickets" element={<MyTicketsPage />} />
            <Route path="/checkout/:reservationId" element={<CheckoutPage />} />
            <Route path="/queue/:eventId" element={<QueuePage />} />
            <Route path="/admin/events" element={<AdminEventsPage />} />
          </Route>
        </Route>

        {/* Public event routes (browsing doesn't require auth) */}
        <Route element={<AppLayout />}>
          <Route path="/events" element={<EventsPage />} />
          <Route path="/events/:eventId" element={<EventDetailPage />} />
        </Route>

        {/* OAuth2 redirect route (public - handles token capture) */}
        <Route path="/oauth2/redirect" element={<OAuth2RedirectPage />} />

        {/* Email verification route (public - with AuthLayout) */}
        <Route element={<AuthLayout />}>
          <Route path="/verify-email" element={<EmailVerifyPage />} />
        </Route>

        {/* Default redirect */}
        <Route path="/" element={<Navigate to="/events" replace />} />
        <Route path="*" element={<Navigate to="/events" replace />} />
      </Routes>
    </Router>
  );
}

export default App;
