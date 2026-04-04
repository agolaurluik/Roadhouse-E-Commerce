import React, { createContext, useContext, useEffect, useState } from 'react';
import { tokenManager } from '../api/tokenManager';
import { fetchUserData as fetchCurrentUser } from '../api/api';

export interface User {
  id?: number | string;
  firstName: string;
  lastName: string;
  email: string;
  phone?: string;
  roles?: string[];
  twoFactorEnabled?: boolean;
  adminTwoFactorRequired?: boolean;
  oauthUser?: boolean;
  oauthProvider?: string;
}

interface AuthContextType {
  user: User | null;
  isAuthenticated: boolean;
  isAdmin: boolean;
  isLoading: boolean;
  login: (user: User) => void;
  logout: () => void;
  setUser: (user: User) => void;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

function isAdminUser(user: User | null): boolean {
  if (!user) return false;

  const roles = user.roles || [];
  const hasAdminRole = roles.some((role) => {
    const normalized = role.toUpperCase();
    return normalized === 'ADMIN'
      || normalized === 'ROLE_ADMIN'
      || normalized === 'SUPER_ADMIN'
      || normalized === 'ROLE_SUPER_ADMIN';
  });

  if (roles.length > 0) return hasAdminRole;

  const adminEmailsFromEnv = (import.meta.env.VITE_ADMIN_EMAILS || '')
    .split(',')
    .map((email: string) => email.trim().toLowerCase())
    .filter(Boolean);

  const fallbackAdminEmails = ['admin@example.com'];
  const effectiveEmails = adminEmailsFromEnv.length ? adminEmailsFromEnv : fallbackAdminEmails;

  return effectiveEmails.includes(user.email.toLowerCase());
}

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUserState] = useState<User | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  // Initialize auth state on app startup
  useEffect(() => {
    const initializeAuth = async () => {
      try {
        // Always attempt to restore session from refresh token cookie
        // HttpOnly cookies are automatically sent by the browser with credentials: "include"
        // even though we can't see them via document.cookie
        const restored = await tokenManager.restoreSession();
        if (restored) {
          // Fetch user data after restoring access token
          const userData = await fetchCurrentUser().catch(() => null);
          if (userData) {
            setUserState(userData);
            setIsLoading(false);
            return;
          }
        }
      } catch (error) {
        console.error('Failed to restore session:', error);
      }
      setIsLoading(false);
    };

    initializeAuth();
  }, []);

  const login = (userData: User) => {
    setUserState(userData);
  };

  const logout = () => {
    setUserState(null);
    tokenManager.clearAuth();
  };

  const setUser = (userData: User) => {
    setUserState(userData);
  };

  const value: AuthContextType = {
    user,
    isAuthenticated: user !== null,
    isAdmin: isAdminUser(user),
    isLoading,
    login,
    logout,
    setUser,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (context === undefined) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
}
