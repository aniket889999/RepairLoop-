import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { get, post, setUnauthorizedHandler, tokenStore } from '../api/client';
import type { AuthResponse, Role, User } from '../api/types';

interface AuthState {
  user: User | null;
  ready: boolean;
  login: (email: string, password: string) => Promise<User>;
  register: (payload: Record<string, unknown>) => Promise<User>;
  logout: () => void;
  logoutEverywhere: () => Promise<void>;
  changePassword: (currentPassword: string, newPassword: string) => Promise<void>;
  hasRole: (...roles: Role[]) => boolean;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [ready, setReady] = useState(false);

  const logout = useCallback(() => {
    tokenStore.clear();
    setUser(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(() => setUser(null));
    if (!tokenStore.get()) {
      setReady(true);
      return;
    }
    get<User>('/api/auth/me')
      .then(setUser)
      .catch(() => tokenStore.clear())
      .finally(() => setReady(true));
  }, []);

  const accept = (r: AuthResponse) => {
    tokenStore.set(r.token);
    setUser(r.user);
    return r.user;
  };

  const value = useMemo<AuthState>(() => ({
    user,
    ready,
    login: async (email, password) => accept(await post<AuthResponse>('/api/auth/login', { email, password })),
    register: async (payload) => accept(await post<AuthResponse>('/api/auth/register', payload)),
    logout,
    logoutEverywhere: async () => {
      await post<void>('/api/auth/logout-all');
      logout();
    },
    changePassword: async (currentPassword, newPassword) => {
      accept(await post<AuthResponse>('/api/auth/change-password', { currentPassword, newPassword }));
    },
    hasRole: (...roles) => !!user && roles.includes(user.role),
  }), [user, ready, logout]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}

export function homeFor(role?: Role) {
  if (role === 'ADMIN') return '/admin';
  if (role === 'TECHNICIAN') return '/technician';
  return '/dashboard';
}
