import { Link, Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import '../../pages/admin/Admin.css';

export function AdminRoute({ children }: { children: React.ReactNode }) {
  const { isAuthenticated, isAdmin, isLoading, user } = useAuth();
  const location = useLocation();
  const requiresAdminTwoFactor = Boolean(user?.adminTwoFactorRequired) && !user?.twoFactorEnabled;

  if (isLoading) {
    return <div className="admin-page">Loading access rights...</div>;
  }

  if (!isAuthenticated) {
    return <Navigate to="/" replace state={{ from: location }} />;
  }

  if (!isAdmin) {
    return <div className="admin-page">You do not have permission to access the admin area.</div>;
  }

  if (requiresAdminTwoFactor) {
    return (
      <section className="admin-page">
        <div className="admin-page-header">
          <h1>Admin Dashboard</h1>
          <Link to="/account" className="admin-link-button">Go to My Account</Link>
        </div>

        <article className="admin-card">
          <h2>Two-factor authentication required</h2>
          <p>Two-factor authentication is required to access the admin dashboard.</p>
          <p>Enable 2FA in My Account and then return here.</p>

          <div className="admin-inline-actions">
            <Link to="/account" className="admin-link-button">Set up 2FA</Link>
            <Link to="/" className="admin-link-button secondary">Back to Store</Link>
          </div>
        </article>
      </section>
    );
  }

  return <>{children}</>;
}