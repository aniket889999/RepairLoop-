import { Bell, LogOut, UserCog, Wrench } from 'lucide-react';
import { useEffect } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { homeFor, useAuth } from '../auth/AuthContext';
import { useAppDispatch, useAppSelector } from '../store';
import { fetchUnread } from '../store/notificationsSlice';

const LINKS = {
  PUBLIC: [['/parts', 'Parts finder'], ['/technicians', 'Technicians'], ['/analyzer', 'Repair vs replace'], ['/impact', 'Impact']],
  CUSTOMER: [['/dashboard', 'Dashboard'], ['/devices', 'My devices'], ['/repairs/new', 'New repair']],
  TECHNICIAN: [['/technician', 'Jobs'], ['/technician/profile', 'My profile']],
  ADMIN: [['/admin', 'Overview'], ['/admin/catalog', 'Catalogue'], ['/admin/users', 'Users'], ['/admin/repairs', 'Repairs']],
} as const;

export function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const dispatch = useAppDispatch();
  const unread = useAppSelector((s) => s.notifications.unread);

  useEffect(() => {
    if (!user) return;
    const load = () => void dispatch(fetchUnread());
    load();
    const t = setInterval(load, 30000);
    return () => clearInterval(t);
  }, [user, location.pathname, dispatch]);

  const roleLinks = user ? LINKS[user.role] : [];
  return (
    <div className="app">
      <header className="topbar">
        <Link to={user ? homeFor(user.role) : '/'} className="brand"><Wrench size={20} /> RepairLoop</Link>
        <nav className="nav">
          {[...roleLinks, ...LINKS.PUBLIC].map(([to, label]) => (
            <NavLink key={to} to={to} end>{label}</NavLink>
          ))}
        </nav>
        <div className="topbar-right">
          {user ? (
            <>
              <Link to="/notifications" className="icon-btn" aria-label={`${unread} unread notifications`}>
                <Bell size={18} />{unread > 0 && <span className="dot">{unread > 9 ? '9+' : unread}</span>}
              </Link>
              <Link to="/account" className="user-chip" title="Account and security">{user.fullName}<small>{user.role.toLowerCase()}</small></Link>
              <Link to="/account" className="icon-btn" aria-label="Account and security"><UserCog size={18} /></Link>
              <button className="icon-btn" onClick={() => { logout(); navigate('/'); }} aria-label="Sign out"><LogOut size={18} /></button>
            </>
          ) : (
            <>
              <Link to="/login" className="btn btn-link">Sign in</Link>
              <Link to="/register" className="btn btn-primary btn-sm">Get started</Link>
            </>
          )}
        </div>
      </header>
      <main className="container"><Outlet /></main>
      <footer className="footer">RepairLoop · Repair more, waste less · Estimates are indicative, not guarantees.</footer>
    </div>
  );
}
