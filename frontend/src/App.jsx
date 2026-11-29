import { Navigate, Route, Routes } from 'react-router-dom';
import { useAuth } from './context/AuthContext';
import NavBar from './components/NavBar';
import ProtectedRoute from './components/ProtectedRoute';
import LoginPage from './pages/LoginPage';
import DashboardPage from './pages/DashboardPage';
import AvailablePoliciesPage from './pages/AvailablePoliciesPage';
import RecommendationPage from './pages/RecommendationPage';
import RegisterPolicyPage from './pages/RegisterPolicyPage';
import PaymentPage from './pages/PaymentPage';
import SearchPage from './pages/SearchPage';

// All pages (routes) of the app.
export default function App() {
  const { user, isAdmin } = useAuth();

  // Home page depends on the role: customers -> dashboard, admin -> search
  const homePage = isAdmin ? '/search' : '/dashboard';

  return (
    <>
      {user && <NavBar />}

      <div className="container pb-5">
        <Routes>
          <Route path="/login" element={user ? <Navigate to={homePage} replace /> : <LoginPage />} />

          {/* Customer pages */}
          <Route path="/dashboard" element={<ProtectedRoute role="CUSTOMER"><DashboardPage /></ProtectedRoute>} />
          <Route path="/products" element={<ProtectedRoute role="CUSTOMER"><AvailablePoliciesPage /></ProtectedRoute>} />
          <Route path="/recommendations" element={<ProtectedRoute role="CUSTOMER"><RecommendationPage /></ProtectedRoute>} />
          <Route path="/register/:productId" element={<ProtectedRoute role="CUSTOMER"><RegisterPolicyPage /></ProtectedRoute>} />

          {/* Customer + admin pages */}
          <Route path="/payments" element={<ProtectedRoute><PaymentPage /></ProtectedRoute>} />
          <Route path="/search" element={<ProtectedRoute><SearchPage /></ProtectedRoute>} />

          {/* Anything else -> home (or login) */}
          <Route path="*" element={<Navigate to={user ? homePage : '/login'} replace />} />
        </Routes>
      </div>
    </>
  );
}
