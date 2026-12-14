import React, { createContext, useCallback, useContext, useMemo, useState } from 'react';
import {
  apiRequest,
  clearStoredSession,
  getStoredToken,
  getStoredUserRaw,
  setStoredSession,
} from '../lib/apiClient';
import type { AuthResponse, UserProfile } from '../types/api';

interface AuthContextValue {
  user: UserProfile | null;
  token: string | null;
  isAuthenticated: boolean;
  isAdmin: boolean;
  login: (email: string, password: string) => Promise<UserProfile>;
  register: (data: {
    email: string;
    password: string;
    fullName: string;
    phone?: string;
  }) => Promise<UserProfile>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

function loadInitialUser(): UserProfile | null {
  try {
    const raw = getStoredUserRaw();
    return raw ? (JSON.parse(raw) as UserProfile) : null;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [token, setToken] = useState<string | null>(() => getStoredToken());
  const [user, setUser] = useState<UserProfile | null>(() => loadInitialUser());

  const persist = useCallback((auth: AuthResponse): UserProfile => {
    setStoredSession(auth.accessToken, JSON.stringify(auth.user));
    setToken(auth.accessToken);
    setUser(auth.user);
    return auth.user;
  }, []);

  const login = useCallback(
    async (email: string, password: string): Promise<UserProfile> => {
      const auth = await apiRequest<AuthResponse>('/api/auth/login', {
        method: 'POST',
        body: JSON.stringify({ email, password }),
      });
      return persist(auth);
    },
    [persist]
  );

  const register = useCallback(
    async (data: {
      email: string;
      password: string;
      fullName: string;
      phone?: string;
    }): Promise<UserProfile> => {
      const auth = await apiRequest<AuthResponse>('/api/auth/register', {
        method: 'POST',
        body: JSON.stringify(data),
      });
      return persist(auth);
    },
    [persist]
  );

  const logout = useCallback(() => {
    clearStoredSession();
    setToken(null);
    setUser(null);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      token,
      isAuthenticated: Boolean(token && user),
      isAdmin: user?.role === 'ADMIN',
      login,
      register,
      logout,
    }),
    [user, token, login, register, logout]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return ctx;
}
