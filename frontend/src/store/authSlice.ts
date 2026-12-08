import { createAsyncThunk, createSlice, type PayloadAction } from '@reduxjs/toolkit';
import { get, post, tokenStore } from '../api/client';
import type { AuthResponse, User } from '../api/types';

/** Redux slice for the signed-in user. The JWT itself lives in localStorage (see api/client). */
export interface AuthSliceState {
  user: User | null;
  ready: boolean;
}

const initialState: AuthSliceState = { user: null, ready: false };

const accept = (r: AuthResponse) => {
  tokenStore.set(r.token);
  return r.user;
};

export const restoreSession = createAsyncThunk('auth/restore', async () => {
  if (!tokenStore.get()) return null;
  try {
    return await get<User>('/api/auth/me');
  } catch {
    tokenStore.clear();
    return null;
  }
});

export const login = createAsyncThunk('auth/login', async (p: { email: string; password: string }) =>
  accept(await post<AuthResponse>('/api/auth/login', p)));

export const register = createAsyncThunk('auth/register', async (payload: Record<string, unknown>) =>
  accept(await post<AuthResponse>('/api/auth/register', payload)));

export const changePassword = createAsyncThunk('auth/changePassword',
  async (p: { currentPassword: string; newPassword: string }) =>
    accept(await post<AuthResponse>('/api/auth/change-password', p)));

export const logoutEverywhere = createAsyncThunk('auth/logoutEverywhere', async () => {
  await post<void>('/api/auth/logout-all');
  tokenStore.clear();
});

const authSlice = createSlice({
  name: 'auth',
  initialState,
  reducers: {
    loggedOut(state) {
      state.user = null;
    },
    userUpdated(state, action: PayloadAction<User>) {
      state.user = action.payload;
    },
  },
  extraReducers: (b) => {
    b.addCase(restoreSession.fulfilled, (s, a) => { s.user = a.payload; s.ready = true; });
    b.addCase(restoreSession.rejected, (s) => { s.user = null; s.ready = true; });
    b.addCase(login.fulfilled, (s, a) => { s.user = a.payload; });
    b.addCase(register.fulfilled, (s, a) => { s.user = a.payload; });
    b.addCase(changePassword.fulfilled, (s, a) => { s.user = a.payload; });
    b.addCase(logoutEverywhere.fulfilled, (s) => { s.user = null; });
  },
});

export const { loggedOut, userUpdated } = authSlice.actions;
export default authSlice.reducer;
