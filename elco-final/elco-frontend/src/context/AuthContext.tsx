import React, { createContext, useContext, useState, useEffect, ReactNode } from 'react';
import { AuthUser, LoginRequest } from '../types';
import { authApi } from '../api/authApi';

interface AuthContextType {
  user: AuthUser | null;
  isLoading: boolean;
  login: (data: LoginRequest) => Promise<void>;
  logout: () => void;
  isAdmin: () => boolean;
  isInstructor: () => boolean;
  isCompliance: () => boolean;
  isManager: () => boolean;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

export const AuthProvider: React.FC<{ children: ReactNode }> = ({ children }) => {
  const [user, setUser] = useState<AuthUser | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    const stored = localStorage.getItem('elco_user');
    const token = localStorage.getItem('elco_token');
    if (stored && token) {
      try {
        setUser(JSON.parse(stored));
      } catch {
        localStorage.removeItem('elco_user');
        localStorage.removeItem('elco_token');
      }
    }
    setIsLoading(false);
  }, []);

  const login = async (data: LoginRequest) => {
    const response = await authApi.login(data);
    if (response.success && response.data) {
      const { accessToken, ...rest } = response.data;
      const authUser: AuthUser = { ...rest, token: accessToken };
      localStorage.setItem('elco_token', accessToken);
      localStorage.setItem('elco_user', JSON.stringify(authUser));
      setUser(authUser);
    } else {
      throw new Error(response.error || 'Login failed');
    }
  };

  const logout = () => {
    localStorage.removeItem('elco_token');
    localStorage.removeItem('elco_user');
    setUser(null);
    window.location.href = '/login';
  };

  const isAdmin      = () => user?.roles.includes('ROLE_ADMIN')      ?? false;
  const isCompliance = () => user?.roles.includes('ROLE_COMPLIANCE')  ?? false;
  const isManager    = () => user?.roles.includes('ROLE_MANAGER')     ?? false;

  // isInstructor returns true for INSTRUCTOR role OR ADMIN (admins can do everything instructors can)
  const isInstructor = () =>
    (user?.roles.includes('ROLE_INSTRUCTOR') || user?.roles.includes('ROLE_ADMIN')) ?? false;

  return (
    <AuthContext.Provider value={{ user, isLoading, login, logout, isAdmin, isInstructor, isCompliance, isManager }}>
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used within AuthProvider');
  return context;
};
