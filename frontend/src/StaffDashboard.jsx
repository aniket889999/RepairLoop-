
import { useCallback, useEffect, useState } from "react";
import {
  Wrench,
  ClipboardList,
  Clock,
  CheckCircle2,
  RefreshCw,
  LogOut,
  UserRoundCog,
  UserCheck,
} from "lucide-react";
import { useNavigate } from "react-router-dom";
import {
  apiRequest,
  getTechnicians,
  assignTechnician,
} from "./api";
import "./StaffDashboard.css";

export default function StaffDashboard() {
  const navigate = useNavigate();
  const token = sessionStorage.getItem("repairloop_token");
  const role = sessionStorage.getItem("repairloop_role");

  const [repairs, setRepairs] = useState([]);
  const [technicians, setTechnicians] = useState([]);
  const [selectedTechnicians, setSelectedTechnicians] = useState({});
  const [estimateValues, setEstimateValues] = useState({});
  const [loading, setLoading] = useState(true);
  const [techniciansLoading, setTechniciansLoading] = useState(true);
  const [error, setError] = useState("");
  const [technicianError, setTechnicianError] = useState("");
  const [updatingId, setUpdatingId] = useState(null);
  const [assigningId, setAssigningId] = useState(null);
  const [savingEstimateId, setSavingEstimateId] = useState(null);
  const [message, setMessage] = useState("");

  const loadRepairs = useCallback(async () => {
    setLoading(true);
    setError("");

    try {
      const data = await apiRequest("/repairs/all", { token });
      setRepairs(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || "Unable to load repair requests.");
    } finally {
      setLoading(false);
    }
  }, [token]);

  const loadTechnicians = useCallback(async () => {
    setTechniciansLoading(true);
    setTechnicianError("");

    try {
      const data = await getTechnicians(token);
      setTechnicians(Array.isArray(data) ? data : []);
    } catch (err) {
      setTechnicianError(
        err.message || "Unable to load technicians."
      );
    } finally {
      setTechniciansLoading(false);
    }
  }, [token]);

  useEffect(() => {
    if (!token || !["STAFF", "ADMIN"].includes(role)) {
      navigate("/", { replace: true });
      return;
    }

    loadRepairs();
    loadTechnicians();
  }, [token, role, navigate, loadRepairs, loadTechnicians]);

  async function changeStatus(repairId, status) {
    setUpdatingId(repairId);
    setError("");
    setMessage("");

    try {
      await apiRequest(`/repairs/${repairId}/status`, {
        method: "PATCH",
        token,
        body: { status },
      });

      setMessage(`Repair #${repairId} updated to ${status}.`);
      await loadRepairs();
    } catch (err) {
      setError(err.message || "Unable to update repair status.");
    } finally {
      setUpdatingId(null);
    }
  }

  function handleTechnicianSelection(repairId, technicianId) {
    setSelectedTechnicians((previous) => ({
      ...previous,
      [repairId]: technicianId,
    }));
  }

  async function handleAssignTechnician(repair) {
    const selectedId = selectedTechnicians[repair.id];

    if (!selectedId) {
      setTechnicianError("Please select a technician first.");
      return;
    }

    setAssigningId(repair.id);
    setTechnicianError("");
    setError("");
    setMessage("");

    try {
      await assignTechnician(
        token,
        repair.id,
        Number(selectedId)
      );

      setMessage(
        `Technician assigned successfully to repair #${repair.id}.`
      );

      await loadRepairs();
    } catch (err) {
      setTechnicianError(
        err.message || "Unable to assign technician."
      );
    } finally {
      setAssigningId(null);
    }
  }

  function handleEstimateChange(repairId, field, value) {
    setEstimateValues((previous) => ({
      ...previous,
      [repairId]: {
        ...previous[repairId],
        [field]: value,
      },
    }));
  }

  async function handleSaveEstimate(event, repair) {
    event.preventDefault();

    const values = estimateValues[repair.id] || {};

    const estimatedCost =
      values.estimatedCost ?? repair.estimatedCost ?? "";

    const estimatedCompletionDate =
      values.estimatedCompletionDate ??
      repair.estimatedCompletionDate ??
      "";

    if (
      String(estimatedCost).trim() === "" ||
      !estimatedCompletionDate
    ) {
      setError(
        `Enter both the estimated cost and completion date for repair #${repair.id}.`
      );
      setMessage("");
      return;
    }

    if (!Number.isFinite(Number(estimatedCost)) ||
        Number(estimatedCost) < 0) {
      setError("Estimated cost must be a valid number of zero or greater.");
      setMessage("");
      return;
    }

    setSavingEstimateId(repair.id);
    setError("");
    setMessage("");

    try {
      await apiRequest(`/repairs/${repair.id}/estimate`, {
        method: "PATCH",
        token,
        body: {
          estimatedCost: String(estimatedCost),
          estimatedCompletionDate,
        },
      });

      setMessage(
        `Cost estimate and expected completion date saved for repair #${repair.id}.`
      );

      await loadRepairs();
    } catch (err) {
      setError(
        err.message || "Unable to save the repair estimate."
      );
    } finally {
      setSavingEstimateId(null);
    }
  }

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

  const assignedCount = repairs.filter(
    (repair) => repair.technicianId != null
  ).length;

  return (
    <div className="staff-dashboard">
      <header className="staff-header">
        <div className="staff-brand">
          <Wrench size={25} />
          <span>
            Repair <strong>Loop</strong>
          </span>
          <span className="staff-badge">STAFF</span>
        </div>

        <div className="staff-header-actions">
          <button
            className="staff-refresh"
            onClick={() => {
              loadRepairs();
              loadTechnicians();
            }}
            disabled={loading || techniciansLoading}
          >
            <RefreshCw size={16} />
            Refresh
          </button>

          <button className="staff-logout" onClick={logout}>
            <LogOut size={16} />
            Logout
          </button>
        </div>
      </header>

      <main className="staff-main">
        <section className="staff-welcome">
          <p className="staff-eyebrow">REPAIR OPERATIONS</p>
          <h1>Staff Dashboard</h1>
          <p>
            Manage customer repair requests, assign technicians,
            update repair statuses, and provide cost estimates.
          </p>
        </section>

        <section className="staff-stats">
          <article className="staff-stat-card">
            <ClipboardList size={23} />
            <p>Total requests</p>
            <h2>{loading ? "—" : repairs.length}</h2>
          </article>

          <article className="staff-stat-card">
            <Clock size={23} />
            <p>Active repairs</p>
            <h2>{loading ? "—" : activeCount}</h2>
          </article>

          <article className="staff-stat-card">
            <CheckCircle2 size={23} />
            <p>Completed repairs</p>
            <h2>{loading ? "—" : completedCount}</h2>
          </article>

          <article className="staff-stat-card">
            <UserCheck size={23} />
            <p>Assigned repairs</p>
            <h2>{loading ? "—" : assignedCount}</h2>
          </article>
        </section>

        <section className="staff-repairs-section">
          <div className="staff-section-heading">
            <div>
              <h2>All repair requests</h2>
              <p>
                Review requests, assign technicians, update statuses,
                and manage repair estimates.
              </p>
            </div>
          </div>

          {message && (
            <div className="staff-success" role="status">
              {message}
            </div>
          )}

          {error && (
            <div className="staff-error" role="alert">
              {error}
            </div>
          )}

          {technicianError && (
            <div className="staff-error" role="alert">
              {technicianError}
            </div>
          )}

          {loading && (
            <p className="staff-empty-message">
              Loading repair requests...
            </p>
          )}

          {!loading && !error && repairs.length === 0 && (
            <p className="staff-empty-message">
              No repair requests have been submitted yet.
            </p>
          )}

          {!loading && repairs.length > 0 && (
            <div className="staff-table-wrapper">
              <table className="staff-table">
                <thead>
                  <tr>
                    <th>Repair</th>
                    <th>Device</th>
                    <th>Customer ID</th>
                    <th>Problem</th>
                    <th>Status</th>
                    <th>Update status</th>
                    <th>Assigned technician</th>
                    <th>Repair estimate</th>
                  </tr>
                </thead>

                <tbody>
                  {repairs.map((repair) => {
                    const assignedTechnician = technicians.find(
                      (technician) =>
                        Number(technician.id) ===
                        Number(repair.technicianId)
                    );

                    const selectedId =
                      selectedTechnicians[repair.id] ??
                      (repair.technicianId != null
                        ? String(repair.technicianId)
                        : "");

                    const estimate = estimateValues[repair.id] || {};

                    const estimatedCost =
                      estimate.estimatedCost ??
                      repair.estimatedCost ??
                      "";

                    const estimatedCompletionDate =
                      estimate.estimatedCompletionDate ??
                      repair.estimatedCompletionDate ??
                      "";

                    return (
                      <tr key={repair.id}>
                        <td>#{repair.id}</td>

                        <td>
                          <strong>
                            {[repair.brand, repair.model]
                              .filter(Boolean)
                              .join(" ") || repair.deviceType}
                          </strong>
                          <div className="staff-device-type">
                            {repair.deviceType}
                          </div>
                        </td>

                        <td>{repair.userId}</td>

                        <td className="staff-problem">
                          {repair.problemDescription}
                        </td>

                        <td>
                          <span
                            className={`staff-status ${(repair.status || "").toLowerCase()}`}
                          >
                            {(repair.status || "UNKNOWN").replaceAll(
                              "_",
                              " "
                            )}
                          </span>
                        </td>

                        <td>
                          <select
                            aria-label={`Update status for repair ${repair.id}`}
                            value={repair.status || "SUBMITTED"}
                            disabled={
                              updatingId === repair.id ||
                              repair.status === "COMPLETED"
                            }
                            onChange={(event) =>
                              changeStatus(
                                repair.id,
                                event.target.value
                              )
                            }
                          >
                            <option value="SUBMITTED" disabled>
                              Submitted
                            </option>
                            <option value="DIAGNOSING">
                              Diagnosing
                            </option>
                            <option value="IN_PROGRESS">
                              In progress
                            </option>
                            <option value="COMPLETED">
                              Completed
                            </option>
                          </select>

                          {updatingId === repair.id && (
                            <span className="staff-updating">
                              Updating...
                            </span>
                          )}
                        </td>

                        <td>
                          <div className="technician-assignment">
                            <div className="assigned-technician">
                              <UserRoundCog size={17} />
                              <span>
                                {repair.technicianId == null
                                  ? "Not assigned"
                                  : assignedTechnician
                                    ? assignedTechnician.fullName
                                    : `Technician #${repair.technicianId}`}
                              </span>
                            </div>

                            <select
                              aria-label={`Select technician for repair ${repair.id}`}
                              value={selectedId}
                              disabled={
                                techniciansLoading ||
                                assigningId === repair.id ||
                                technicians.length === 0
                              }
                              onChange={(event) =>
                                handleTechnicianSelection(
                                  repair.id,
                                  event.target.value
                                )
                              }
                            >
                              <option value="">
                                {techniciansLoading
                                  ? "Loading technicians..."
                                  : technicians.length === 0
                                    ? "No technicians available"
                                    : "Select technician"}
                              </option>

                              {technicians.map((technician) => (
                                <option
                                  key={technician.id}
                                  value={String(technician.id)}
                                >
                                  {technician.fullName} ({technician.email})
                                </option>
                              ))}
                            </select>

                            <button
                              type="button"
                              className="staff-refresh"
                              disabled={
                                !selectedId ||
                                assigningId === repair.id ||
                                Number(selectedId) ===
                                  Number(repair.technicianId)
                              }
                              onClick={() =>
                                handleAssignTechnician(repair)
                              }
                            >
                              {assigningId === repair.id
                                ? "Assigning..."
                                : repair.technicianId == null
                                  ? "Assign"
                                  : "Reassign"}
                            </button>
                          </div>
                        </td>

                        <td>
                          <form
                            className="repair-estimate"
                            onSubmit={(event) =>
                              handleSaveEstimate(event, repair)
                            }
                          >
                            <label>
                              Cost (₹)
                              <input
                                type="number"
                                min="0"
                                step="0.01"
                                required
                                value={estimatedCost}
                                placeholder="e.g. 1500"
                                onChange={(event) =>
                                  handleEstimateChange(
                                    repair.id,
                                    "estimatedCost",
                                    event.target.value
                                  )
                                }
                              />
                            </label>

                            <label>
                              Expected completion
                              <input
                                type="date"
                                required
                                min={new Date()
                                  .toLocaleDateString("en-CA")}
                                value={estimatedCompletionDate}
                                onChange={(event) =>
                                  handleEstimateChange(
                                    repair.id,
                                    "estimatedCompletionDate",
                                    event.target.value
                                  )
                                }
                              />
                            </label>

                            <button
                              type="submit"
                              className="staff-refresh"
                              disabled={savingEstimateId === repair.id}
                            >
                              {savingEstimateId === repair.id
                                ? "Saving..."
                                : "Save Estimate"}
                            </button>
                          </form>

                          {repair.estimatedCost != null &&
                            repair.estimatedCompletionDate && (
                              <p className="saved-estimate">
                                Saved: ₹
                                {Number(repair.estimatedCost).toFixed(2)}
                                <br />
                                Due: {repair.estimatedCompletionDate}
                              </p>
                            )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </main>
    </div>
  );
}
