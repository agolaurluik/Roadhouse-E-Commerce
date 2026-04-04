import { useEffect } from "react";
import { Routes, Route, useLocation } from "react-router-dom";
import { Layout } from "./components/Layout";
import { AuthProvider } from "./context/AuthContext";
import './App.css'

import { Home } from "./pages/Home";
import { About } from "./pages/About";
import { Contact } from "./pages/Contact";
import { ProductsPage } from "./pages/ProductsPage";
import { OAuthCallback } from "./pages/OAuthCallback";
import { Checkout } from "./pages/Checkout";
import { CheckoutConfirmation } from "./pages/CheckoutConfirmation";
import { CartPage } from "./pages/Cart";
import { OrderHistory } from "./pages/OrderHistory";
import { MyAccount } from "./pages/MyAccount";
import { ResetPassword } from "./pages/ResetPassword";
import { NotFound } from "./pages/NotFound";
import { AdminRoute } from "./components/Admin/AdminRoute";
import { AdminLayout } from "./pages/admin/AdminLayout";
import { AdminProducts } from "./pages/admin/AdminProducts";
import { AdminCategories } from "./pages/admin/AdminCategories";
import { AdminBrands } from "./pages/admin/AdminBrands";
import { AdminOrders } from "./pages/admin/AdminOrders";
import { AdminUsers } from "./pages/admin/AdminUsers";
import { AdminReservations } from "./pages/admin/AdminReservations";
import { AdminReviews } from "./pages/admin/AdminReviews";
import { AdminContactMessages } from "./pages/admin/AdminContactMessages";

const BRAND_TITLE = "Roadhouse Strings";

const ROUTE_TITLES: Record<string, string> = {
  "/": "Roadhouse Strings | Guitar Shop",
  "/products": "Products | Roadhouse Strings",
  "/about": "About Us | Roadhouse Strings",
  "/contact": "Contact | Roadhouse Strings",
  "/cart": "Cart | Roadhouse Strings",
  "/checkout": "Checkout | Roadhouse Strings",
  "/checkout/confirmation": "Order Confirmation | Roadhouse Strings",
  "/orders": "Order History | Roadhouse Strings",
  "/account": "My Account | Roadhouse Strings",
  "/oauth/callback": "Signing In | Roadhouse Strings",
  "/reset-password": "Reset Password | Roadhouse Strings",
};

const ADMIN_ROUTE_TITLES: Record<string, string> = {
  products: "Admin Products | Roadhouse Strings",
  categories: "Admin Categories | Roadhouse Strings",
  brands: "Admin Brands | Roadhouse Strings",
  orders: "Admin Orders | Roadhouse Strings",
  users: "Admin Users | Roadhouse Strings",
  reservations: "Admin Reservations | Roadhouse Strings",
  reviews: "Admin Reviews | Roadhouse Strings",
  "contact-messages": "Admin Messages | Roadhouse Strings",
};

function getTitleForPath(pathname: string) {
  const normalizedPath = (pathname.replace(/\/+$/, "") || "/").toLowerCase();

  if (normalizedPath === "/admin") {
    return `Admin | ${BRAND_TITLE}`;
  }

  if (normalizedPath.startsWith("/admin/")) {
    const adminSection = normalizedPath.split("/")[2] || "";
    return ADMIN_ROUTE_TITLES[adminSection] || `Admin | ${BRAND_TITLE}`;
  }

  if (normalizedPath in ROUTE_TITLES) {
    return ROUTE_TITLES[normalizedPath];
  }

  return `Page Not Found | ${BRAND_TITLE}`;
}

function App() {
  const { pathname } = useLocation();

  useEffect(() => {
    document.title = getTitleForPath(pathname);
  }, [pathname]);

  return (
    <AuthProvider>
      <Routes>
        <Route element={<Layout />}>
          <Route path="/" element={<Home />} />
          <Route path="/products" element={<ProductsPage />} />
          <Route path="/about" element={<About />} />
          <Route path="/contact" element={<Contact />} />
          <Route path="/cart" element={<CartPage />} />
          <Route path="/checkout" element={<Checkout />} />
          <Route path="/checkout/confirmation" element={<CheckoutConfirmation />} />
          <Route path="/orders" element={<OrderHistory />} />
          <Route path="/account" element={<MyAccount />} />
          <Route
            path="/admin"
            element={
              <AdminRoute>
                <AdminLayout />
              </AdminRoute>
            }
          >
            <Route path="products" element={<AdminProducts />} />
            <Route path="categories" element={<AdminCategories />} />
            <Route path="brands" element={<AdminBrands />} />
            <Route path="orders" element={<AdminOrders />} />
            <Route path="users" element={<AdminUsers />} />
            <Route path="reservations" element={<AdminReservations />} />
            <Route path="reviews" element={<AdminReviews />} />
            <Route path="contact-messages" element={<AdminContactMessages />} />
          </Route>
          <Route path="*" element={<NotFound />} />
        </Route>
        <Route path="/oauth/callback" element={<OAuthCallback />} />
        <Route path="/reset-password" element={<ResetPassword />} />
      </Routes>
    </AuthProvider>
  );
}

export default App;