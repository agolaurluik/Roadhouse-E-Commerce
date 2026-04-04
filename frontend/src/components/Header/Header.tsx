import { useState, useRef, useEffect } from "react";
import { Link } from "react-router-dom";
import { LoginModal } from "../LoginModal/LoginModal";
import { logoutUser } from "../../api/api";
import { useAuth } from "../../context/AuthContext";
import { Searchbar } from "./Searchbar";
import { CartPreview } from "./CartPreview";
import { useCartCount } from "./useCartCount";
import './Header.css';
import { Guitar, House, LogIn, PersonStanding, Phone } from 'lucide-react';

export function Header() {
  const { user, isAuthenticated, isAdmin, logout } = useAuth();
  const [isLoginOpen, setIsLoginOpen] = useState(false);
  const [showAccountMenu, setShowAccountMenu] = useState(false);
  const [menuPosition, setMenuPosition] = useState({ top: 0, left: 0 });
  const profileBtnRef = useRef<HTMLButtonElement>(null);
  const cartCount = useCartCount(isAuthenticated);

  const userName = user ? `${user.firstName} ${user.lastName}` : 'User';
  const userEmail = user?.email || 'user@example.com';

  const handleLogout = async () => {
    try {
      await logoutUser();
    } finally {
      logout();
      setShowAccountMenu(false);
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

  // Close menu when clicking outside
  useEffect(() => {
    if (!showAccountMenu) return;

    const handleClickOutside = (e: MouseEvent) => {
      if (profileBtnRef.current && !profileBtnRef.current.contains(e.target as Node)) {
        setShowAccountMenu(false);
      }
    };

    document.addEventListener('click', handleClickOutside);
    return () => document.removeEventListener('click', handleClickOutside);
  }, [showAccountMenu]);

  return (
    <>
      {/* LOGIN MODAL */}
      <LoginModal
        isOpen={isLoginOpen}
        onClose={() => setIsLoginOpen(false)}
      />

      <header className="header">
        <div className="header_container">
          {/* Top row: Logo and Search */}
          <div className="header_flex">
            <div className="header-logo"></div>
            <Searchbar />
          </div>

          {/* Bottom row: Both navs on same row */}
          <div className="header_flex2">
            {/* Nav 1: Cart and Login/Profile */}
            

            {/* Nav 2: Home, Products, About, Contact */}
            <nav className="nav-content2">
              <ul>
                <li><Link to={'/'}><House size={24} strokeWidth={3} /><span>Home</span></Link></li>
                <li><Link to={'/Products'}><Guitar size={24} strokeWidth={3} /><span>Products</span></Link></li>
                <li><Link to={'/About'}><PersonStanding size={24} strokeWidth={3} /><span>About us</span></Link></li>
                <li><Link to={'/Contact'}><Phone size={24} strokeWidth={3} /><span>Contact</span></Link></li>
              </ul>
            </nav>

            <nav className="nav-content">
              <ul>
                <li>
                  <CartPreview cartCount={cartCount} isAuthenticated={isAuthenticated} />
                </li>
                <li>
                  {isAuthenticated ? (
                    <div className="user-profile">
                      <button
                        ref={profileBtnRef}
                        className="profile-btn"
                        onClick={handleProfileClick}
                      >
                        {/*on hover shows full name when added title  var*/}
                        <span className="profile-name" title={userName}>{userName}</span>
                        <span className="profile-email" title={userEmail}>{userEmail}</span>
                      </button>
                      {showAccountMenu && (
                        <div 
                          className="account-menu"
                          style={{
                            position: 'fixed',
                            top: `${menuPosition.top}px`,
                            left: `${menuPosition.left}px`,
                          }}
                        >
                          <Link
                            className="menu-item"
                            to="/account"
                            onClick={() => setShowAccountMenu(false)}
                          >
                            My Account
                          </Link>
                          <Link
                            className="menu-item"
                            to="/orders"
                            onClick={() => setShowAccountMenu(false)}
                          >
                            Order History
                          </Link>
                          {isAdmin && (
                            <Link
                              className="menu-item"
                              to="/admin/products"
                              onClick={() => setShowAccountMenu(false)}
                            >
                              Admin Dashboard
                            </Link>
                          )}
                          <button className="menu-item logout-btn" onClick={handleLogout}>
                            Logout
                          </button>
                        </div>
                      )}
                    </div>
                  ) : (
                    <button 
                      className="login-btn"
                      onClick={() => setIsLoginOpen(true)}>
                      <LogIn />
                      <span>Login</span>
                    </button>
                  )}
                </li>
              </ul>
            </nav>
          </div>
        </div>
      </header>
    </>
  )
}