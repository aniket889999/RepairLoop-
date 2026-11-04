
import { useState } from "react";
import {
  Wrench,
  Mail,
  Lock,
  UserRound,
  Phone,
  ArrowRight,
  Recycle,
} from "lucide-react";

import {
  BrowserRouter,
  Routes,
  Route,
  Navigate,
  useNavigate,
} from "react-router-dom";

import { loginUser, registerUser } from "./api";
import Dashboard from "./Dashboard";
import NewRepair from "./NewRepair";
import StaffDashboard from "./StaffDashboard";
import "./App.css";

function AuthPage() {
  const navigate = useNavigate();

  const [mode, setMode] = useState("login");
  const [form, setForm] = useState({
    fullName: "",
    email: "",
    password: "",
    phone: "",
  });
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");

  function updateField(event) {
    setForm({
      ...form,
      [event.target.name]: event.target.value,
    });
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setMessage("");
    setError("");
    setLoading(true);

    try {
      if (mode === "register") {
        await registerUser(form);

        setMessage(
          "Account created successfully! You can now sign in."
        );

        setForm({
          fullName: "",
          email: form.email,
          password: "",
          phone: "",
        });

        setMode("login");
      } else {
        const result = await loginUser({
          email: form.email,
          password: form.password,
        });

        if (!result?.token) {
          throw new Error(
            "Login response did not contain a token."
          );
        }

        sessionStorage.setItem(
          "repairloop_token",
          result.token
        );

        sessionStorage.setItem(
          "repairloop_role",
          result.role || "CUSTOMER"
        );

        sessionStorage.setItem(
          "repairloop_user_id",
          String(result.userId ?? "")
        );

        // Redirect users according to their role.
        if (
          result.role === "STAFF" ||
          result.role === "ADMIN"
        ) {
          navigate("/staff", { replace: true });
        } else {
          navigate("/dashboard", { replace: true });
        }
      }
    } catch (err) {
      setError(
        err.message ||
          "Something went wrong. Please try again."
      );
    } finally {
      setLoading(false);
    }
  }

  const isRegister = mode === "register";

  return (
    <div className="auth-page">
      <header className="brand-header">
        <a
          className="brand"
          href="/"
          onClick={(event) => {
            event.preventDefault();
            setMode("login");
            setMessage("");
            setError("");
          }}
        >
          <Wrench size={27} strokeWidth={2.5} />
          <span>
            Repair <strong>Loop</strong>
          </span>
        </a>
      </header>

      <main className="auth-container">
        <div className="auth-icon">
          <Wrench size={29} />
        </div>

        <p className="eyebrow">
          {isRegister ? "JOIN REPAIRLOOP" : "WELCOME BACK"}
        </p>

        <h1>
          {isRegister
            ? "Create your account"
            : "Sign in to RepairLoop"}
        </h1>

        <p className="auth-subtitle">
          {isRegister
            ? "Create an account to manage your electronics repairs."
            : "Your repairs, updates, and devices—all in one place."}
        </p>

        <div className="auth-tabs">
          <button
            type="button"
            className={!isRegister ? "active" : ""}
            onClick={() => {
              setMode("login");
              setMessage("");
              setError("");
            }}
          >
            Sign in
          </button>

          <button
            type="button"
            className={isRegister ? "active" : ""}
            onClick={() => {
              setMode("register");
              setMessage("");
              setError("");
            }}
          >
            Create account
          </button>
        </div>

        <form className="auth-form" onSubmit={handleSubmit}>
          {isRegister && (
            <>
              <label htmlFor="fullName">Full name</label>

              <div className="input-wrap">
                <UserRound size={19} />
                <input
                  id="fullName"
                  name="fullName"
                  placeholder="Enter your full name"
                  value={form.fullName}
                  onChange={updateField}
                  autoComplete="name"
                  required
                />
              </div>

              <label htmlFor="phone">Phone number</label>

              <div className="input-wrap">
                <Phone size={19} />
                <input
                  id="phone"
                  name="phone"
                  type="tel"
                  placeholder="Enter your phone number"
                  value={form.phone}
                  onChange={updateField}
                  autoComplete="tel"
                  required
                />
              </div>
            </>
          )}

          <label htmlFor="email">Email address</label>

          <div className="input-wrap">
            <Mail size={19} />
            <input
              id="email"
              name="email"
              type="email"
              placeholder="you@example.com"
              value={form.email}
              onChange={updateField}
              autoComplete="email"
              required
            />
          </div>

          <label htmlFor="password">Password</label>

          <div className="input-wrap">
            <Lock size={19} />
            <input
              id="password"
              name="password"
              type="password"
              placeholder="Enter your password"
              value={form.password}
              onChange={updateField}
              autoComplete={
                isRegister
                  ? "new-password"
                  : "current-password"
              }
              required
            />
          </div>

          {message && (
            <div className="success-message" role="status">
              {message}
            </div>
          )}

          {error && (
            <div className="error-message" role="alert">
              {error}
            </div>
          )}

          <button
            className="submit-button"
            type="submit"
            disabled={loading}
          >
            {loading
              ? "Please wait..."
              : isRegister
                ? "Create account"
                : "Sign in"}

            {!loading && <ArrowRight size={20} />}
          </button>
        </form>

        <div className="auth-footer">
          <Lock size={16} />
          <span>
            Your account is protected with secure authentication.
          </span>
        </div>

        <div className="auth-sustainability">
          <Recycle size={16} />
          Repair better. Waste less.
        </div>
      </main>
    </div>
  );
}

function ProtectedDashboard() {
  const token = sessionStorage.getItem("repairloop_token");
  const role = sessionStorage.getItem("repairloop_role");

  if (!token) {
    return <Navigate to="/" replace />;
  }

  // Staff should use the staff dashboard.
  if (role === "STAFF" || role === "ADMIN") {
    return <Navigate to="/staff" replace />;
  }

  return <Dashboard />;
}

function ProtectedNewRepair() {
  const token = sessionStorage.getItem("repairloop_token");
  const role = sessionStorage.getItem("repairloop_role");

  if (!token) {
    return <Navigate to="/" replace />;
  }

  if (role === "STAFF" || role === "ADMIN") {
    return <Navigate to="/staff" replace />;
  }

  return <NewRepair />;
}

function ProtectedStaffDashboard() {
  const token = sessionStorage.getItem("repairloop_token");
  const role = sessionStorage.getItem("repairloop_role");

  if (!token) {
    return <Navigate to="/" replace />;
  }

  if (role !== "STAFF" && role !== "ADMIN") {
    return <Navigate to="/dashboard" replace />;
  }

  return <StaffDashboard />;
}

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<AuthPage />} />

        <Route
          path="/dashboard"
          element={<ProtectedDashboard />}
        />

        <Route
          path="/new-repair"
          element={<ProtectedNewRepair />}
        />

        <Route
          path="/staff"
          element={<ProtectedStaffDashboard />}
        />

        <Route
          path="*"
          element={<Navigate to="/" replace />}
        />
      </Routes>
    </BrowserRouter>
  );
}
