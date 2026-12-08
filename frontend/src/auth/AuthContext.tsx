import { useCallback, useEffect, type ReactNode } from 'react';
import { setUnauthorizedHandler, tokenStore } from '../api/client';
import type { Role, User } from '../api/types';
import { useAppDispatch, useAppSelector } from '../store';
import * as authActions from '../store/authSlice';
import { resetNotifications } from '../store/notificationsSlice';

/**
 * Restores the session once on start-up and wires 401 responses to the Redux store.
 * Auth state itself lives in the Redux `auth` slice.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const dispatch = useAppDispatch();
  useEffect(() => {
    setUnauthorizedHandler(() => dispatch(authActions.loggedOut()));
    void dispatch(authActions.restoreSession());
  }, [dispatch]);
  return <>{children}</>;
}

/** Custom hook over the Redux auth slice; pages use this instead of touching the store directly. */
export function useAuth() {
  const dispatch = useAppDispatch();
  const user = useAppSelector((s) => s.auth.user);
  const ready = useAppSelector((s) => s.auth.ready);

  const logout = useCallback(() => {
    tokenStore.clear();
    dispatch(authActions.loggedOut());
    dispatch(resetNotifications());
  }, [dispatch]);

  return {
    user,
    ready,
    login: (email: string, password: string): Promise<User> =>
      dispatch(authActions.login({ email, password })).unwrap(),
    register: (payload: Record<string, unknown>): Promise<User> =>
      dispatch(authActions.register(payload)).unwrap(),
    logout,
    logoutEverywhere: async () => {
      await dispatch(authActions.logoutEverywhere()).unwrap();
      dispatch(resetNotifications());
    },
    changePassword: async (currentPassword: string, newPassword: string) => {
      await dispatch(authActions.changePassword({ currentPassword, newPassword })).unwrap();
    },
    hasRole: (...roles: Role[]) => !!user && roles.includes(user.role),
  };
}

export function homeFor(role?: Role) {
  if (role === 'ADMIN') return '/admin';
  if (role === 'TECHNICIAN') return '/technician';
  return '/dashboard';
}
