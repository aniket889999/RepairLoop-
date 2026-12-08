import { lazy, Suspense, type ReactElement } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import type { Role } from './api/types';
import { homeFor, useAuth } from './auth/AuthContext';
import { Layout } from './components/Layout';
import { Spinner } from './components/ui';

const AdminCatalog = lazy(() => import('./pages/admin/AdminCatalog').then((m) => ({ default: m.AdminCatalog })));
const AdminOverview = lazy(() => import('./pages/admin/AdminOverview').then((m) => ({ default: m.AdminOverview })));
const AdminRepairs = lazy(() => import('./pages/admin/AdminRepairs').then((m) => ({ default: m.AdminRepairs })));
const AdminUsers = lazy(() => import('./pages/admin/AdminUsers').then((m) => ({ default: m.AdminUsers })));
const Account = lazy(() => import('./pages/Account').then((m) => ({ default: m.Account })));
const ForgotPassword = lazy(() => import('./pages/ForgotPassword').then((m) => ({ default: m.ForgotPassword })));
const ResetPassword = lazy(() => import('./pages/ResetPassword').then((m) => ({ default: m.ResetPassword })));
const Analyzer = lazy(() => import('./pages/Analyzer').then((m) => ({ default: m.Analyzer })));
const CustomerDashboard = lazy(() => import('./pages/customer/CustomerDashboard').then((m) => ({ default: m.CustomerDashboard })));
const Devices = lazy(() => import('./pages/customer/Devices').then((m) => ({ default: m.Devices })));
const NewRepair = lazy(() => import('./pages/customer/NewRepair').then((m) => ({ default: m.NewRepair })));
const Impact = lazy(() => import('./pages/Impact').then((m) => ({ default: m.Impact })));
const Home = lazy(() => import('./pages/Home').then((m) => ({ default: m.Home })));
const Login = lazy(() => import('./pages/Login').then((m) => ({ default: m.Login })));
const Notifications = lazy(() => import('./pages/Notifications').then((m) => ({ default: m.Notifications })));
const PartsFinder = lazy(() => import('./pages/PartsFinder').then((m) => ({ default: m.PartsFinder })));
const Register = lazy(() => import('./pages/Register').then((m) => ({ default: m.Register })));
const RepairDetail = lazy(() => import('./pages/RepairDetail').then((m) => ({ default: m.RepairDetail })));
const TechDashboard = lazy(() => import('./pages/technician/TechDashboard').then((m) => ({ default: m.TechDashboard })));
const TechProfile = lazy(() => import('./pages/technician/TechProfile').then((m) => ({ default: m.TechProfile })));
const TechnicianProfile = lazy(() => import('./pages/TechnicianProfile').then((m) => ({ default: m.TechnicianProfile })));
const Technicians = lazy(() => import('./pages/Technicians').then((m) => ({ default: m.Technicians })));

function RequireRole({ roles, children }: { roles?: Role[]; children: ReactElement }) {
  const { user, ready } = useAuth();
  if (!ready) return <Spinner />;
  if (!user) return <Navigate to="/login" replace />;
  if (roles && !roles.includes(user.role)) return <Navigate to={homeFor(user.role)} replace />;
  return children;
}

export default function App() {
  const { user, ready } = useAuth();
  return (
    <Suspense fallback={<Spinner />}>
    <Routes>
      <Route element={<Layout />}>
        <Route index element={ready && user ? <Navigate to={homeFor(user.role)} replace /> : <Home />} />
        <Route path="login" element={<Login />} />
        <Route path="register" element={<Register />} />
        <Route path="forgot-password" element={<ForgotPassword />} />
        <Route path="reset-password" element={<ResetPassword />} />
        <Route path="account" element={<RequireRole><Account /></RequireRole>} />
        <Route path="parts" element={<PartsFinder />} />
        <Route path="analyzer" element={<Analyzer />} />
        <Route path="impact" element={<Impact />} />
        <Route path="technicians" element={<Technicians />} />
        <Route path="technicians/:id" element={<TechnicianProfile />} />

        <Route path="dashboard" element={<RequireRole roles={['CUSTOMER']}><CustomerDashboard /></RequireRole>} />
        <Route path="devices" element={<RequireRole roles={['CUSTOMER']}><Devices /></RequireRole>} />
        <Route path="repairs/new" element={<RequireRole roles={['CUSTOMER']}><NewRepair /></RequireRole>} />
        <Route path="repairs/:id" element={<RequireRole><RepairDetail /></RequireRole>} />
        <Route path="notifications" element={<RequireRole><Notifications /></RequireRole>} />

        <Route path="technician" element={<RequireRole roles={['TECHNICIAN']}><TechDashboard /></RequireRole>} />
        <Route path="technician/jobs" element={<Navigate to="/technician" replace />} />
        <Route path="technician/profile" element={<RequireRole roles={['TECHNICIAN']}><TechProfile /></RequireRole>} />

        <Route path="admin" element={<RequireRole roles={['ADMIN']}><AdminOverview /></RequireRole>} />
        <Route path="admin/catalog" element={<RequireRole roles={['ADMIN']}><AdminCatalog /></RequireRole>} />
        <Route path="admin/users" element={<RequireRole roles={['ADMIN']}><AdminUsers /></RequireRole>} />
        <Route path="admin/repairs" element={<RequireRole roles={['ADMIN']}><AdminRepairs /></RequireRole>} />
        <Route path="*" element={<div className="empty">Page not found.</div>} />
      </Route>
    </Routes>
    </Suspense>
  );
}