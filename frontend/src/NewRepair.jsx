
import { useState } from "react";
import { ArrowLeft, Wrench, Smartphone } from "lucide-react";
import { useNavigate } from "react-router-dom";
import { createRepair } from "./api";
import "./NewRepair.css";

export default function NewRepair() {
  const navigate = useNavigate();
  const token = sessionStorage.getItem("repairloop_token");

  const [form, setForm] = useState({
    deviceType: "Mobile Phone",
    brand: "",
    model: "",
    problemDescription: "",
  });

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  function updateField(event) {
    setForm({
      ...form,
      [event.target.name]: event.target.value,
    });
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setError("");

    if (!token) {
      navigate("/", { replace: true });
      return;
    }

    setLoading(true);

    try {
      await createRepair(token, {
        deviceType: form.deviceType,
        brand: form.brand.trim(),
        model: form.model.trim(),
        problemDescription: form.problemDescription.trim(),
      });

      navigate("/dashboard", { replace: true });
    } catch (err) {
      setError(
        err.message || "Unable to create your repair request."
      );
    } finally {
      setLoading(false);
    }
  }

  return (
    <main className="new-repair-page">
      <header className="new-repair-header">
        <button
          className="back-button"
          onClick={() => navigate("/dashboard")}
          type="button"
        >
          <ArrowLeft size={18} />
          Back to dashboard
        </button>

        <div className="new-repair-brand">
          <Wrench size={23} />
          Repair <strong>Loop</strong>
        </div>
      </header>

      <section className="new-repair-container">
        <div className="new-repair-heading-icon">
          <Smartphone size={27} />
        </div>

        <p className="new-repair-eyebrow">DEVICE CARE</p>
        <h1>Request a repair</h1>

        <p className="new-repair-description">
          Tell us about your device and the problem you're experiencing.
        </p>

        <form className="new-repair-form" onSubmit={handleSubmit}>
          <label htmlFor="deviceType">Device type</label>
          <select
            id="deviceType"
            name="deviceType"
            value={form.deviceType}
            onChange={updateField}
            required
          >
            <option value="Mobile Phone">Mobile Phone</option>
            <option value="Laptop">Laptop</option>
            <option value="Tablet">Tablet</option>
            <option value="Desktop Computer">Desktop Computer</option>
            <option value="Television">Television</option>
            <option value="Other">Other</option>
          </select>

          <label htmlFor="brand">Brand</label>
          <input
            id="brand"
            name="brand"
            value={form.brand}
            onChange={updateField}
            placeholder="e.g. Samsung"
            maxLength={100}
            required
          />

          <label htmlFor="model">Model</label>
          <input
            id="model"
            name="model"
            value={form.model}
            onChange={updateField}
            placeholder="e.g. Galaxy A54"
            maxLength={150}
            required
          />

          <label htmlFor="problemDescription">
            Describe the problem
          </label>
          <textarea
            id="problemDescription"
            name="problemDescription"
            value={form.problemDescription}
            onChange={updateField}
            placeholder="Describe the issue with your device..."
            rows={5}
            maxLength={1000}
            required
          />

          {error && (
            <div className="new-repair-error" role="alert">
              {error}
            </div>
          )}

          <button
            className="new-repair-submit"
            type="submit"
            disabled={loading}
          >
            {loading ? "Submitting..." : "Submit repair request"}
          </button>
        </form>

        <p className="new-repair-footnote">
          Your request will be linked to your authenticated account.
        </p>
      </section>
    </main>
  );
}
