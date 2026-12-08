import { describe, expect, it } from 'vitest';
import type { User } from '../api/types';
import auth, { loggedOut, login, restoreSession } from './authSlice';
import compare, { MAX_COMPARE, clearCompare, modelChosen, togglePart } from './compareSlice';
import notifications, { fetchUnread, markedRead } from './notificationsSlice';

const user = { id: 1, fullName: 'Diya', email: 'd@x.dev', role: 'CUSTOMER', enabled: true, createdAt: '' } as User;

describe('authSlice', () => {
  it('becomes ready after the session is restored and clears on logout', () => {
    let s = auth(undefined, { type: '@@init' });
    expect(s).toEqual({ user: null, ready: false });
    s = auth(s, restoreSession.fulfilled(user, 'r'));
    expect(s.ready).toBe(true);
    expect(s.user?.fullName).toBe('Diya');
    s = auth(s, loggedOut());
    expect(s.user).toBeNull();
  });

  it('stores the user after login', () => {
    const s = auth({ user: null, ready: true }, login.fulfilled(user, 'r', { email: 'd@x.dev', password: 'x' }));
    expect(s.user?.email).toBe('d@x.dev');
  });
});

describe('compareSlice', () => {
  it('caps the selection and resets it when the model changes', () => {
    let s = compare(undefined, modelChosen(7));
    for (let id = 1; id <= MAX_COMPARE + 2; id++) s = compare(s, togglePart(id));
    expect(s.partIds).toHaveLength(MAX_COMPARE);
    s = compare(s, togglePart(1));
    expect(s.partIds).not.toContain(1);
    s = compare(s, modelChosen(8));
    expect(s.partIds).toEqual([]);
    s = compare(compare(s, togglePart(3)), clearCompare());
    expect(s.partIds).toEqual([]);
  });
});

describe('notificationsSlice', () => {
  it('tracks the unread count', () => {
    let s = notifications(undefined, fetchUnread.fulfilled(5, 'r'));
    expect(s.unread).toBe(5);
    s = notifications(s, markedRead(2));
    expect(s.unread).toBe(3);
    s = notifications(s, markedRead(undefined));
    expect(s.unread).toBe(0);
  });
});
