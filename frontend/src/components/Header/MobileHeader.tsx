import { useState, useRef, useEffect } from "react";
import { Link } from "react-router-dom";
import { LoginModal } from "../LoginModal/LoginModal";
import { logoutUser } from "../../api/api";
import { useAuth } from "../../context/AuthContext";
import { Searchbar } from "./Searchbar";
import { useCartCount } from "./useCartCount";
import './MobileHeader.css';
import { House, Guitar, PersonStanding, Phone, LogIn, ShoppingCart, User, Menu, X } from 'lucide-react';

export function MobileHeader() {
  const { user, isAuthenticated, isAdmin, logout } = useAuth();
  const [isLoginOpen, setIsLoginOpen] = useState(false);
  const [showAccountMenu, setShowAccountMenu] = useState(false);
  const [showMobileMenu, setShowMobileMenu] = useState(false);
  const [menuPosition, setMenuPosition] = useState({ top: 0, left: 0 });
  const profileBtnRef = useRef<HTMLButtonElement>(null);
  const cartCount = useCartCount(isAuthenticated);

  const handleLogout = async () => {
    try {
      await logoutUser();
    } finally {
      logout();
      setShowAccountMenu(false);
      setShowMobileMenu(false);
    }
  };

  const handleProfileClick = () => {
    if (profileBtnRef.current) {
      const rect = profileBtnRef.current.getBoundingClientRect();
      setMenuPosition({
        top: rect.bottom + 8,
        left: rect.left,
      });
    }
    setShowAccountMenu(!showAccountMenu);
  };

  useEffect(() => {
    if (!showAccountMenu && !showMobileMenu) return;

    const handleClickOutside = (e: MouseEvent) => {
      if (profileBtnRef.current && !profileBtnRef.current.contains(e.target as Node)) {
        setShowAccountMenu(false);
      }
    };

    document.addEventListener('click', handleClickOutside);
    return () => document.removeEventListener('click', handleClickOutside);
  }, [showAccountMenu, showMobileMenu]);

  return (
    <>
      <LoginModal isOpen={isLoginOpen} onClose={() => setIsLoginOpen(false)} />

      <header className="mobile-header">
        <div className="mobile-header__top">
          <div className="mobile-header__logo">Roadhouse Strings</div>
        </div>

        <div className="mobile-header__bottom">
          <button
            className="mobile-header__menu-toggle"
            onClick={() => setShowMobileMenu(!showMobileMenu)}
            aria-label="Toggle menu"
          >
            {showMobileMenu ? <X size={24} /> : <Menu size={24} />}
          </button>

          <div className="mobile-header__search">
            <Searchbar />
          </div>

          <nav className={`mobile-header__nav ${showMobileMenu ? 'mobile-header__nav--open' : ''}`}>
            <ul>
              <li>
                <Link to="/" onClick={() => setShowMobileMenu(false)}>
                  <House size={20} />
                  <span>Home</span>
                </Link>
              </li>
              <li>
                <Link to="/products" onClick={() => setShowMobileMenu(false)}>
                  <Guitar size={20} />
                  <span>Products</span>
                </Link>
              </li>
              <li>
                <Link to="/about" onClick={() => setShowMobileMenu(false)}>
                  <PersonStanding size={20} />
                  <span>About</span>
                </Link>
              </li>
              <li>
                <Link to="/contact" onClick={() => setShowMobileMenu(false)}>
                  <Phone size={20} />
                  <span>Contact</span>
                </Link>
              </li>
              <li className="mobile-header__cart-item">
                <Link to="/cart" onClick={() => setShowMobileMenu(false)} className="mobile-header__cart-link">
                  <ShoppingCart size={20} />
                  <span>Cart</span>
                  {cartCount > 0 && <span className="mobile-header__cart-badge">{cartCount}</span>}
                </Link>
              </li>
              <li>
                {isAuthenticated ? (
                  <div className="mobile-header__user-menu">
                    <button
                      ref={profileBtnRef}
                      className="mobile-header__profile-btn"
                      onClick={handleProfileClick}
                    >
                      <User size={20} />
                      <span>{user?.firstName || 'User'}</span>
                    </button>
                    {showAccountMenu && (
                      <div 
                        className="mobile-header__account-menu"
                        style={{
                          position: 'fixed',
                          top: `${menuPosition.top}px`,
                          left: `${menuPosition.left}px`,
                        }}
                      >
                        <Link
                          className="mobile-header__menu-item"
                          to="/account"
                          onClick={() => {
                            setShowAccountMenu(false);
                            setShowMobileMenu(false);
                          }}
                        >
                          My Account
                        </Link>
                        <Link
                          className="mobile-header__menu-item"
                          to="/orders"
                          onClick={() => {
                            setShowAccountMenu(false);
                            setShowMobileMenu(false);
                          }}
                        >
                          Order History
                        </Link>
                        {isAdmin && (
                          <Link
                            className="mobile-header__menu-item"
                            to="/admin/products"
                            onClick={() => {
                              setShowAccountMenu(false);
                              setShowMobileMenu(false);
                            }}
                          >
                            Admin Dashboard
                          </Link>
                        )}
                        <button 
                          className="mobile-header__menu-item mobile-header__logout-btn" 
                          onClick={handleLogout}
                        >
                          Logout
                        </button>
                      </div>
                    )}
                  </div>
                ) : (
                  <button 
                    className="mobile-header__login-btn"
                    onClick={() => {
                      setIsLoginOpen(true);
                      setShowMobileMenu(false);
                    }}
                  >
                    <LogIn size={20} />
                    <span>Login</span>
                  </button>
                )}
              </li>
            </ul>
          </nav>
        </div>
      </header>
    </>
  );
}
