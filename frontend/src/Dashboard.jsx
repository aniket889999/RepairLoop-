
import { useEffect, useState } from "react";
import {
  Wrench,
  ClipboardList,
  Clock,
  CheckCircle2,
  Plus,
  LogOut,
  Recycle,
  Smartphone,
  CircleCheck,
  Circle,
  History,
} from "lucide-react";
import { useNavigate } from "react-router-dom";
import { getMyRepairs, getRepairHistory } from "./api";
import "./Dashboard.css";

const REPAIR_STAGES = [
  { value: "SUBMITTED", label: "Submitted", description: "Request received" },
  { value: "DIAGNOSING", label: "Diagnosing", description: "Device inspection" },
  { value: "IN_PROGRESS", label: "In Progress", description: "Repair underway" },
  { value: "COMPLETED", label: "Completed", description: "Repair finished" },
];

function formatDateTime(value) {
  if (!value) return "Time unavailable";

  const date = new Date(value);

  if (Number.isNaN(date.getTime())) return "Time unavailable";

  return date.toLocaleString(undefined, {
    dateStyle: "medium",
    timeStyle: "short",
  });
}

function RepairTimeline({ status, history = [], loading, error }) {
  const currentIndex = REPAIR_STAGES.findIndex(
    (stage) => stage.value === status
  );
  const safeIndex = currentIndex < 0 ? 0 : currentIndex;

  return (
    <div className="repair-timeline-container">
      <div
        className="repair-timeline"
        aria-label={`Repair progress: ${status || "SUBMITTED"}`}
      >
        {REPAIR_STAGES.map((stage, index) => {
          const completed = index < safeIndex;
          const current = index === safeIndex;

          return (
            <div
              className={`timeline-step ${
                completed ? "is-complete" : ""
              } ${current ? "is-current" : ""}`}
              key={stage.value}
            >
              <div className="timeline-marker">
                {completed ? (
                  <CircleCheck size={20} />
                ) : current ? (
                  <CheckCircle2 size={20} />
                ) : (
                  <Circle size={20} />
                )}
              </div>

              <div className="timeline-step-text">
                <strong>{stage.label}</strong>
                <span>{stage.description}</span>
              </div>

              {index < REPAIR_STAGES.length - 1 && (
                <div className="timeline-connector" />
              )}
            </div>
          );
        })}
      </div>

      <div className="repair-history">
        <h4>
          <History size={17} />
          Status history
        </h4>

        {loading && (
          <p className="dashboard-message">Loading status history...</p>
        )}

        {!loading && error && (
          <p className="history-message">
            {error}
          </p>
        )}

        {!loading && !error && history.length === 0 && (
          <p className="history-message">
            No status history is available yet.
          </p>
        )}

        {!loading && !error && history.length > 0 && (
          <ol className="history-list">
            {history.map((item, index) => (
              <li
                className="history-item"
                key={item.id ?? `${item.newStatus}-${item.changedAt}-${index}`}
              >
                <span className="history-dot" />

                <div className="history-item-content">
                  <strong>
                    {item.newStatus
                      ? item.newStatus.replaceAll("_", " ")
                      : "Status updated"}
                  </strong>

                  {item.previousStatus && (
                    <p className="history-transition">
                      From {item.previousStatus.replaceAll("_", " ")}
                    </p>
                  )}

                  <p className="history-meta">
                    {formatDateTime(item.changedAt)}
                  </p>

                  <p className="history-meta">
                    Updated by: {item.changedByName || "User not recorded"}
                  </p>
                </div>
              </li>
            ))}
          </ol>
        )}
      </div>
    </div>
  );
}

export default function Dashboard() {
  const navigate = useNavigate();
  const [repairs, setRepairs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [historyByRepair, setHistoryByRepair] = useState({});
  const [historyLoading, setHistoryLoading] = useState({});
  const [historyErrors, setHistoryErrors] = useState({});

  const token = sessionStorage.getItem("repairloop_token");
  const role = sessionStorage.getItem("repairloop_role") || "CUSTOMER";

  useEffect(() => {
    if (!token) {
      navigate("/", { replace: true });
      return;
    }

    let cancelled = false;

    getMyRepairs(token)
      .then((data) => {
        if (cancelled) return;
        const repairList = Array.isArray(data) ? data : data?.content || [];
        setRepairs(repairList);
      })
      .catch((err) => {
        if (!cancelled) {
          setError(err.message || "Unable to load repairs.");
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [token, navigate]);

  useEffect(() => {
    if (!token || repairs.length === 0) return;

    let cancelled = false;

    async function loadHistories() {
      const results = await Promise.all(
        repairs.map(async (repair) => {
          try {
            const history = await getRepairHistory(repair.id, token);
            return {
              repairId: repair.id,
              history: Array.isArray(history) ? history : [],
              error: "",
            };
          } catch (err) {
            return {
              repairId: repair.id,
              history: [],
              error:
                err.message ||
                "Unable to load history. Please refresh the page.",
            };
          }
        })
      );

      if (cancelled) return;

      const historyMap = {};
      const loadingMap = {};
      const errorMap = {};

      results.forEach((result) => {
        historyMap[result.repairId] = result.history;
        loadingMap[result.repairId] = false;
        errorMap[result.repairId] = result.error;
      });

      setHistoryByRepair(historyMap);
      setHistoryLoading(loadingMap);
      setHistoryErrors(errorMap);
    }

    const initialLoading = {};
    repairs.forEach((repair) => {
      initialLoading[repair.id] = true;
    });
    setHistoryLoading(initialLoading);
    setHistoryErrors({});

    loadHistories();

    return () => {
      cancelled = true;
    };
  }, [repairs, token]);

  function logout() {
    sessionStorage.removeItem("repairloop_token");
    sessionStorage.removeItem("repairloop_role");
    sessionStorage.removeItem("repairloop_user_id");
    navigate("/", { replace: true });
  }

  const activeCount = repairs.filter(
    (repair) => repair.status !== "COMPLETED"
  ).length;

  const completedCount = repairs.filter(
    (repair) => repair.status === "COMPLETED"
  ).length;

  return (
    <div className="dashboard">
      <header className="dashboard-header">
        <a
          className="dashboard-brand"
          href="/dashboard"
          onClick={(event) => {
            event.preventDefault();
            navigate("/dashboard");
          }}
        >
          <Wrench size={25} />
          <span>Repair <strong>Loop</strong></span>
        </a>

        <div className="dashboard-header-actions">
          <span className="role-label">{role}</span>
          <button className="logout-button" onClick={logout}>
            <LogOut size={17} />
            Logout
          </button>
        </div>
      </header>

      <main className="dashboard-main">
        <section className="dashboard-welcome">
          <div>
            <p className="dashboard-eyebrow">YOUR REPAIR SPACE</p>
            <h1>Welcome to RepairLoop</h1>
            <p className="dashboard-subtitle">
              Manage your device repairs, track progress, and extend the life
              of your electronics.
            </p>
          </div>

          <button
            className="new-repair-button"
            onClick={() => navigate("/new-repair")}
          >
            <Plus size={19} />
            New repair
          </button>
        </section>

        <section className="stats-grid">
          <article className="stat-card">
            <div className="stat-icon">
              <ClipboardList size={23} />
            </div>
            <p>Total repairs</p>
            <h2>{loading ? "—" : repairs.length}</h2>
          </article>

          <article className="stat-card">
            <div className="stat-icon">
              <Clock size={23} />
            </div>
            <p>Active repairs</p>
            <h2>{loading ? "—" : activeCount}</h2>
          </article>

          <article className="stat-card">
            <div className="stat-icon">
              <CheckCircle2 size={23} />
            </div>
            <p>Completed</p>
            <h2>{loading ? "—" : completedCount}</h2>
          </article>
        </section>

        <section className="repairs-section">
          <div className="section-heading">
            <div>
              <h2>Your repair requests</h2>
              <p>Keep track of every device you submit for repair.</p>
            </div>
          </div>

          {loading && <p className="dashboard-message">Loading repairs...</p>}

          {!loading && error && (
            <div className="dashboard-error">{error}</div>
          )}

          {!loading && !error && repairs.length === 0 && (
            <div className="empty-state">
              <div className="empty-icon">
                <Smartphone size={30} />
              </div>
              <h3>No repairs yet</h3>
              <p>
                Start by submitting a repair request for your electronic
                device.
              </p>
              <button
                className="new-repair-button"
                onClick={() => navigate("/new-repair")}
              >
                <Plus size={18} />
                Create your first repair
              </button>
            </div>
          )}

          {!loading && !error && repairs.length > 0 && (
            <div className="repair-list">
              {repairs.map((repair) => (
                <article className="repair-card" key={repair.id}>
                  <div className="repair-device-icon">
                    <Smartphone size={24} />
                  </div>

                  <div className="repair-details">
                    <h3>
                      {repair.deviceName ||
                        [repair.brand, repair.model]
                          .filter(Boolean)
                          .join(" ") ||
                        repair.deviceType ||
                        "Device repair"}
                    </h3>
                    <p>
                      {repair.problemDescription ||
                        repair.problem ||
                        "No description provided"}
                    </p>
                    <span>Repair ID: #{repair.id}</span>
                    {repair.createdAt && (
                      <span>
                        {" "}· Submitted{" "}
                        {new Date(repair.createdAt).toLocaleDateString()}
                      </span>
                    )}
                    {repair.estimatedCost != null && (
                      <span className="repair-estimate">
                        Estimated cost: ₹
                        {Number(repair.estimatedCost).toLocaleString("en-IN", {
                          minimumFractionDigits: 2,
                          maximumFractionDigits: 2,
                        })}
                      </span>
                    )}
                    {repair.estimatedCompletionDate && (
                      <span className="repair-estimate">
                        Expected completion:{" "}
                        {new Date(
                          `${repair.estimatedCompletionDate}T00:00:00`
                        ).toLocaleDateString()}
                      </span>
                    )}
                  </div>

                  <span
                    className={`repair-status ${(repair.status || "SUBMITTED").toLowerCase()}`}
                  >
                    {(repair.status || "SUBMITTED").replaceAll("_", " ")}
                  </span>

                  <div className="repair-progress-section">
                    <h4>Repair progress</h4>
                    <RepairTimeline
                      status={repair.status || "SUBMITTED"}
                      history={historyByRepair[repair.id] || []}
                      loading={!!historyLoading[repair.id]}
                      error={historyErrors[repair.id] || ""}
                    />
                  </div>
                </article>
              ))}
            </div>
          )}
        </section>

        <section className="sustainability-note">
          <Recycle size={23} />
          <div>
            <h3>Repair more. Waste less.</h3>
            <p>
              Every repair helps extend device life and reduce electronic waste.
            </p>
          </div>
        </section>
      </main>
    </div>
  );
}
