import { Link, NavLink, Outlet } from 'react-router-dom';
import './Admin.css';

export function AdminLayout() {
  return (
    <section className="admin-page">
      <div className="admin-page-header">
        <h1>Admin Management</h1>
        <Link to="/" className="admin-link-button">Back to Store</Link>
      </div>

      <nav className="admin-tabs">
        <NavLink to="products" className={({ isActive }) => isActive ? 'admin-tab active' : 'admin-tab'}>
          Products
        </NavLink>
        <NavLink to="categories" className={({ isActive }) => isActive ? 'admin-tab active' : 'admin-tab'}>
          Categories
        </NavLink>
        <NavLink to="brands" className={({ isActive }) => isActive ? 'admin-tab active' : 'admin-tab'}>
          Brands
        </NavLink>
        <NavLink to="orders" className={({ isActive }) => isActive ? 'admin-tab active' : 'admin-tab'}>
          Orders & Refunds
        </NavLink>
        <NavLink to="users" className={({ isActive }) => isActive ? 'admin-tab active' : 'admin-tab'}>
          Users & Roles
        </NavLink>
        <NavLink to="reservations" className={({ isActive }) => isActive ? 'admin-tab active' : 'admin-tab'}>
          Stock Reservations
        </NavLink>
        <NavLink to="reviews" className={({ isActive }) => isActive ? 'admin-tab active' : 'admin-tab'}>
          Review Moderation
        </NavLink>
        <NavLink to="contact-messages" className={({ isActive }) => isActive ? 'admin-tab active' : 'admin-tab'}>
          Contact Messages
        </NavLink>
      </nav>

      <Outlet />
    </section>
  );
}