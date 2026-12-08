import { createAsyncThunk, createSlice } from '@reduxjs/toolkit';
import { get } from '../api/client';

/** Unread notification badge shared by the header and the notifications page. */
export interface NotificationsState {
  unread: number;
}

export const fetchUnread = createAsyncThunk('notifications/fetchUnread', async () =>
  (await get<{ count: number }>('/api/notifications/unread-count')).count);

const notificationsSlice = createSlice({
  name: 'notifications',
  initialState: { unread: 0 } as NotificationsState,
  reducers: {
    markedRead(state, action: { payload: number | undefined }) {
      state.unread = action.payload === undefined ? 0 : Math.max(0, state.unread - action.payload);
    },
    reset(state) {
      state.unread = 0;
    },
  },
  extraReducers: (b) => {
    b.addCase(fetchUnread.fulfilled, (s, a) => { s.unread = a.payload; });
  },
});

export const { markedRead, reset: resetNotifications } = notificationsSlice.actions;
export default notificationsSlice.reducer;
