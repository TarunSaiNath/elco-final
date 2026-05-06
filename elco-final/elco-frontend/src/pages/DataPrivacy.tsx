import React, { useEffect, useState, useCallback } from "react";
import { privacyApi } from "../api/privacyApi";
import { useAuth } from "../context/AuthContext";
import {
  RetentionPolicy,
  UpdateRetentionPolicyRequest,
  PurgeReport,
  DataSubjectRequest,
  CreateDsrRequest,
  ProcessDsrRequest,
  BreachAlert,
  PrivacyDashboard,
  DataType,
  DsrStatus,
  DsrType,
} from "../types";

// ── Helpers ───────────────────────────────────────────────────────────────────
const fmtDate = (s?: string) =>
  s
    ? new Date(s).toLocaleDateString("en-US", {
        month: "short",
        day: "numeric",
        year: "numeric",
      })
    : "—";

const fmtDateTime = (s?: string) =>
  s
    ? new Date(s).toLocaleString("en-US", {
        month: "short",
        day: "numeric",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit",
      })
    : "—";

const DATA_TYPE_LABELS: Record<DataType, string> = {
  AUDIT_LOGS: "Audit Logs",
  ENROLLMENTS: "Enrollments",
  CERTIFICATIONS: "Certifications",
  SUPPORT_CASES: "Support Cases",
  ASSESSMENT_RESULTS: "Assessment Results",
  PII_USER_DATA: "PII / User Data",
};

const DATA_TYPE_ICONS: Record<DataType, string> = {
  AUDIT_LOGS: "🔍",
  ENROLLMENTS: "📝",
  CERTIFICATIONS: "🏆",
  SUPPORT_CASES: "🎫",
  ASSESSMENT_RESULTS: "📊",
  PII_USER_DATA: "👤",
};

const DSR_TYPE_COLOR: Record<DsrType, string> = {
  ACCESS: "#3b82f6",
  ERASURE: "#ef4444",
  RECTIFICATION: "#f59e0b",
  PORTABILITY: "#8b5cf6",
};

const DSR_STATUS_COLOR: Record<DsrStatus, string> = {
  PENDING: "#f59e0b",
  IN_REVIEW: "#3b82f6",
  COMPLETED: "#16a34a",
  REJECTED: "#6b7280",
  OVERDUE: "#dc2626",
};

type Tab = "dashboard" | "policies" | "dsr" | "breaches" | "my-dsr";

const Badge: React.FC<{ label: string; color: string }> = ({
  label,
  color,
}) => (
  <span
    style={{
      display: "inline-block",
      padding: "2px 10px",
      borderRadius: 999,
      fontSize: 11,
      fontWeight: 700,
      letterSpacing: 0.3,
      background: color + "18",
      color,
      border: `1px solid ${color}40`,
    }}
  >
    {label}
  </span>
);

const StatCard: React.FC<{
  label: string;
  value: number | string;
  color: string;
  icon: string;
  warn?: boolean;
}> = ({ label, value, color, icon, warn }) => (
  <div
    className="card"
    style={{
      textAlign: "center",
      border: warn && Number(value) > 0 ? `2px solid ${color}` : undefined,
    }}
  >
    <div style={{ fontSize: 28, marginBottom: 4 }}>{icon}</div>
    <div style={{ fontSize: 28, fontWeight: 800, color }}>{value}</div>
    <div style={{ fontSize: 13, color: "var(--text-muted)", marginTop: 2 }}>
      {label}
    </div>
  </div>
);

// ── Main Component ────────────────────────────────────────────────────────────
const DataPrivacy: React.FC = () => {
  const { user } = useAuth();
  const isAdmin = user?.roles.includes("ROLE_ADMIN") ?? false;
  // FIX: compute these once at the top — used everywhere for role-gating
  const isAdminOrCompliance =
    (user?.roles.includes("ROLE_ADMIN") ||
      user?.roles.includes("ROLE_COMPLIANCE")) ??
    false;

  // Default tab: admins/compliance see dashboard; everyone else sees their own rights
  const [tab, setTab] = useState<Tab>(
    isAdminOrCompliance ? "dashboard" : "my-dsr",
  );
  const [msg, setMsg] = useState<{
    type: "success" | "danger";
    text: string;
  } | null>(null);
  const [loading, setLoading] = useState(true);

  // Dashboard
  const [dashboard, setDashboard] = useState<PrivacyDashboard | null>(null);

  // Policies (admin/compliance only)
  const [policies, setPolicies] = useState<RetentionPolicy[]>([]);
  const [editPolicy, setEditPolicy] = useState<RetentionPolicy | null>(null);
  const [policyForm, setPolicyForm] = useState<UpdateRetentionPolicyRequest>({
    retentionDays: 365,
    autoPurgeEnabled: false,
    description: "",
  });
  const [purgeReport, setPurgeReport] = useState<PurgeReport | null>(null);
  const [purgingType, setPurgingType] = useState<DataType | null>(null);

  // DSRs — admin view
  const [dsrs, setDsrs] = useState<DataSubjectRequest[]>([]);
  const [dsrStatusFilter, setDsrStatusFilter] = useState("");
  const [dsrTypeFilter, setDsrTypeFilter] = useState("");
  const [selectedDsr, setSelectedDsr] = useState<DataSubjectRequest | null>(
    null,
  );
  const [processForm, setProcessForm] = useState<ProcessDsrRequest>({
    status: "COMPLETED",
    resolutionNotes: "",
  });
  const [showExport, setShowExport] = useState(false);

  // My DSRs — self-service
  const [myDsrs, setMyDsrs] = useState<DataSubjectRequest[]>([]);
  const [newDsrForm, setNewDsrForm] = useState<CreateDsrRequest>({
    requestType: "ACCESS",
    reason: "",
  });
  const [showNewDsr, setShowNewDsr] = useState(false);

  // Breach alerts (admin/compliance only)
  const [breaches, setBreaches] = useState<BreachAlert[]>([]);
  const [resolveForm, setResolveForm] = useState("");
  const [resolvingId, setResolvingId] = useState<number | null>(null);

  const flash = (type: "success" | "danger", text: string) => {
    setMsg({ type, text });
    setTimeout(() => setMsg(null), 6000);
  };

  // ── Load helpers — each one is role-gated so it never fires a 403 ────────

  const loadDashboard = useCallback(async () => {
    if (!isAdminOrCompliance) return; // guard: only admin/compliance
    try {
      const res = await privacyApi.getDashboard();
      if (res.success) setDashboard(res.data);
    } catch (e) {
      // silently skip — user may not have permission
    }
  }, [isAdminOrCompliance]);

  const loadPolicies = useCallback(async () => {
    if (!isAdminOrCompliance) return; // FIX: guard was missing, caused 403 for learners
    try {
      const res = await privacyApi.getPolicies();
      if (res.success) setPolicies(res.data);
    } catch (e) {
      // silently skip
    }
  }, [isAdminOrCompliance]);

  const loadDsrs = useCallback(async () => {
    if (!isAdminOrCompliance) return; // guard: admin/compliance only
    try {
      const res = await privacyApi.getDsrs({
        status: dsrStatusFilter || undefined,
        type: dsrTypeFilter || undefined,
        size: 50,
      });
      if (res.success) setDsrs(res.data.content);
    } catch (e) {
      // silently skip
    }
  }, [isAdminOrCompliance, dsrStatusFilter, dsrTypeFilter]);

  const loadMyDsrs = useCallback(async () => {
    // everyone can call this — it fetches only their own DSRs
    try {
      const res = await privacyApi.getMyDsrs();
      if (res.success) setMyDsrs(res.data);
    } catch (e) {
      // silently skip
    }
  }, []);

  const loadBreaches = useCallback(async () => {
    if (!isAdminOrCompliance) return; // guard: admin/compliance only
    try {
      const res = await privacyApi.getBreaches();
      if (res.success) setBreaches(res.data);
    } catch (e) {
      // silently skip
    }
  }, [isAdminOrCompliance]);

  // ── Initial load — role-gated so no 403 ever fires for regular users ──────
  useEffect(() => {
    const init = async () => {
      setLoading(true);
      try {
        if (isAdminOrCompliance) {
          // Admin/Compliance: load everything in parallel
          await Promise.all([
            loadDashboard(),
            loadPolicies(),
            loadDsrs(),
            loadBreaches(),
            loadMyDsrs(),
          ]);
        } else {
          // Learners / Managers: only load their own DSRs
          await loadMyDsrs();
        }
      } finally {
        setLoading(false);
      }
    };
    init();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isAdminOrCompliance]);

  // ── Tab-switch reloads — each guarded ────────────────────────────────────
  useEffect(() => {
    if (tab === "dsr" && isAdminOrCompliance) loadDsrs();
  }, [tab, dsrStatusFilter, dsrTypeFilter]); // eslint-disable-line

  useEffect(() => {
    if (tab === "my-dsr") loadMyDsrs();
  }, [tab]); // eslint-disable-line

  useEffect(() => {
    if (tab === "breaches" && isAdminOrCompliance) loadBreaches();
  }, [tab]); // eslint-disable-line

  useEffect(() => {
    if (tab === "policies" && isAdminOrCompliance) loadPolicies();
  }, [tab]); // eslint-disable-line

  // ── Policy actions ────────────────────────────────────────────────────────
  const openEdit = (p: RetentionPolicy) => {
    setEditPolicy(p);
    setPolicyForm({
      retentionDays: p.retentionDays,
      autoPurgeEnabled: p.autoPurgeEnabled,
      description: p.description || "",
    });
  };

  const savePolicy = async () => {
    if (!editPolicy) return;
    try {
      const res = await privacyApi.updatePolicy(editPolicy.id, policyForm);
      if (res.success) {
        setPolicies((prev) =>
          prev.map((p) => (p.id === editPolicy.id ? res.data : p)),
        );
        setEditPolicy(null);
        flash("success", "Policy updated successfully");
      }
    } catch (e: any) {
      flash("danger", e.response?.data?.error || "Failed to update policy");
    }
  };

  const runPurge = async (dataType: DataType, dryRun: boolean) => {
    setPurgingType(dataType);
    try {
      const res = await privacyApi.runPurge(dataType, dryRun);
      if (res.success) {
        setPurgeReport(res.data);
        flash("success", res.data.message);
        if (!dryRun) loadPolicies();
      }
    } catch (e: any) {
      flash("danger", e.response?.data?.error || "Purge failed");
    } finally {
      setPurgingType(null);
    }
  };

  // ── DSR actions ───────────────────────────────────────────────────────────
  const submitMyDsr = async () => {
    try {
      const res = await privacyApi.createDsr(newDsrForm);
      if (res.success) {
        setMyDsrs((prev) => [res.data, ...prev]);
        setShowNewDsr(false);
        setNewDsrForm({ requestType: "ACCESS", reason: "" });
        flash(
          "success",
          "Your request has been submitted. We will respond within 30 days.",
        );
      }
    } catch (e: any) {
      flash("danger", e.response?.data?.error || "Submission failed");
    }
  };

  const processDsr = async () => {
    if (!selectedDsr) return;
    try {
      const res = await privacyApi.processDsr(selectedDsr.id, processForm);
      if (res.success) {
        setDsrs((prev) =>
          prev.map((d) => (d.id === selectedDsr.id ? res.data : d)),
        );
        setSelectedDsr(null);
        flash("success", "DSR processed");
        loadDashboard();
      }
    } catch (e: any) {
      flash("danger", e.response?.data?.error || "Failed to process DSR");
    }
  };

  const toggleLegalHold = async (dsr: DataSubjectRequest) => {
    try {
      const res = await privacyApi.setLegalHold(dsr.id, !dsr.legalHold);
      if (res.success) {
        setDsrs((prev) => prev.map((d) => (d.id === dsr.id ? res.data : d)));
        flash(
          "success",
          dsr.legalHold ? "Legal hold released" : "Legal hold applied",
        );
      }
    } catch (e: any) {
      flash("danger", "Failed to update legal hold");
    }
  };

  // ── Breach actions ────────────────────────────────────────────────────────
  const resolveAlert = async (id: number) => {
    if (!resolveForm.trim()) {
      flash("danger", "Please describe the resolution action");
      return;
    }
    try {
      const res = await privacyApi.resolveAlert(id, {
        resolutionAction: resolveForm,
      });
      if (res.success) {
        setBreaches((prev) => prev.filter((b) => b.id !== id));
        setResolvingId(null);
        setResolveForm("");
        flash("success", "Alert resolved");
        loadDashboard();
      }
    } catch (e: any) {
      flash("danger", "Failed to resolve alert");
    }
  };

  const triggerBreachCheck = async () => {
    try {
      await privacyApi.triggerBreachCheck();
      await loadBreaches();
      flash("success", "Breach scan completed");
    } catch {
      flash("danger", "Scan failed");
    }
  };

  // ── Render ────────────────────────────────────────────────────────────────
  if (loading)
    return (
      <div className="loading-container">
        <div className="spinner"></div>
      </div>
    );

  const tabs: { key: Tab; label: string }[] = [
    ...(isAdminOrCompliance
      ? [
          { key: "dashboard" as Tab, label: "🏠 Overview" },
          { key: "policies" as Tab, label: "📋 Retention Policies" },
          {
            key: "dsr" as Tab,
            label: `📩 DSR Queue${dashboard && dashboard.openDsrCount > 0 ? ` (${dashboard.openDsrCount})` : ""}`,
          },
          {
            key: "breaches" as Tab,
            label: `⚠️ Breach Alerts${dashboard && dashboard.unresolvedBreachCount > 0 ? ` (${dashboard.unresolvedBreachCount})` : ""}`,
          },
        ]
      : []),
    { key: "my-dsr", label: "👤 My Privacy Rights" },
  ];

  return (
    <div>
      {/* Header */}
      <div className="page-header">
        <div>
          <h1 className="page-title">Data Retention &amp; Privacy</h1>
          <p className="page-subtitle">
            Manage your data retention and privacy settings
          </p>
        </div>
        {isAdmin && tab === "breaches" && (
          <button className="btn btn-secondary" onClick={triggerBreachCheck}>
            🔍 Run Breach Scan
          </button>
        )}
        {tab === "my-dsr" && (
          <button
            className="btn btn-primary"
            onClick={() => setShowNewDsr(true)}
          >
            + Submit Privacy Request
          </button>
        )}
      </div>

      {msg && (
        <div
          className={`alert alert-${msg.type}`}
          style={{ marginBottom: 16, position: "relative" }}
        >
          {msg.text}
          <button
            onClick={() => setMsg(null)}
            style={{
              position: "absolute",
              right: 12,
              top: 8,
              background: "none",
              border: "none",
              cursor: "pointer",
            }}
          >
            ✕
          </button>
        </div>
      )}

      {/* Tabs */}
      <div
        style={{
          display: "flex",
          gap: 4,
          marginBottom: 20,
          borderBottom: "2px solid var(--border)",
          flexWrap: "wrap",
        }}
      >
        {tabs.map((t) => (
          <button
            key={t.key}
            onClick={() => setTab(t.key)}
            style={{
              padding: "8px 18px",
              background: "none",
              border: "none",
              cursor: "pointer",
              fontWeight: tab === t.key ? 700 : 400,
              color: tab === t.key ? "var(--primary)" : "var(--text-muted)",
              borderBottom:
                tab === t.key
                  ? "2px solid var(--primary)"
                  : "2px solid transparent",
              marginBottom: -2,
              fontSize: 14,
            }}
          >
            {t.label}
          </button>
        ))}
      </div>

      {/* ══ TAB: Dashboard ══ */}
      {tab === "dashboard" && isAdminOrCompliance && (
        <div>
          {dashboard ? (
            <>
              <div
                style={{
                  display: "grid",
                  gridTemplateColumns: "repeat(auto-fill,minmax(160px,1fr))",
                  gap: 14,
                  marginBottom: 24,
                }}
              >
                <StatCard
                  label="Retention Policies"
                  value={dashboard.totalPolicies}
                  color="#3b82f6"
                  icon="📋"
                />
                <StatCard
                  label="Auto-Purge Enabled"
                  value={dashboard.autoPurgeEnabledCount}
                  color="#16a34a"
                  icon="🗑️"
                />
                <StatCard
                  label="Open DSRs"
                  value={dashboard.openDsrCount}
                  color="#f59e0b"
                  icon="📩"
                  warn
                />
                <StatCard
                  label="Overdue DSRs"
                  value={dashboard.overdueDsrCount}
                  color="#dc2626"
                  icon="⏰"
                  warn
                />
                <StatCard
                  label="Unresolved Breaches"
                  value={dashboard.unresolvedBreachCount}
                  color="#dc2626"
                  icon="⚠️"
                  warn
                />
                <StatCard
                  label="Users on Legal Hold"
                  value={dashboard.usersOnLegalHold}
                  color="#8b5cf6"
                  icon="🔒"
                />
              </div>

              {dashboard.activeBreaches.length > 0 && (
                <div
                  className="card"
                  style={{ marginBottom: 20, border: "2px solid #dc2626" }}
                >
                  <h3 style={{ margin: "0 0 12px", color: "#dc2626" }}>
                    ⚠️ Active Retention Breaches
                  </h3>
                  {dashboard.activeBreaches.map((b) => (
                    <div
                      key={b.id}
                      style={{
                        background: "#fef2f2",
                        border: "1px solid #fecaca",
                        borderRadius: 8,
                        padding: "10px 14px",
                        marginBottom: 8,
                      }}
                    >
                      <strong>{DATA_TYPE_LABELS[b.dataType]}</strong>
                      {" — "}
                      {b.recordCount.toLocaleString()} records exceed the{" "}
                      {b.policyRetentionDays}-day policy
                      <span
                        style={{
                          color: "#6b7280",
                          fontSize: 12,
                          marginLeft: 8,
                        }}
                      >
                        Detected {fmtDate(b.createdAt)}
                      </span>
                    </div>
                  ))}
                </div>
              )}

              {dashboard.recentDsrs.length > 0 && (
                <div className="card">
                  <h3 style={{ margin: "0 0 14px" }}>
                    Recent Data Subject Requests
                  </h3>
                  <div className="table-wrapper">
                    <table>
                      <thead>
                        <tr>
                          <th>Subject</th>
                          <th>Type</th>
                          <th>Status</th>
                          <th>Submitted</th>
                          <th>Due</th>
                        </tr>
                      </thead>
                      <tbody>
                        {dashboard.recentDsrs.map((d) => (
                          <tr key={d.id}>
                            <td>
                              <strong>{d.subjectName}</strong>
                              <div
                                style={{
                                  fontSize: 11,
                                  color: "var(--text-muted)",
                                }}
                              >
                                {d.subjectEmail}
                              </div>
                            </td>
                            <td>
                              <Badge
                                label={d.requestType}
                                color={DSR_TYPE_COLOR[d.requestType]}
                              />
                            </td>
                            <td>
                              <Badge
                                label={d.status}
                                color={DSR_STATUS_COLOR[d.status]}
                              />
                            </td>
                            <td style={{ fontSize: 12 }}>
                              {fmtDateTime(d.submittedAt)}
                            </td>
                            <td
                              style={{
                                fontSize: 12,
                                color: d.overdue ? "#dc2626" : undefined,
                                fontWeight: d.overdue ? 700 : 400,
                              }}
                            >
                              {fmtDate(d.dueDate)} {d.overdue && "⚠️"}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}
            </>
          ) : (
            <div className="card">
              <div className="empty-state">
                <div className="empty-icon">📊</div>
                <div className="empty-title">Loading dashboard...</div>
              </div>
            </div>
          )}
        </div>
      )}

      {/* ══ TAB: Retention Policies (US16 AC1) ══ */}
      {tab === "policies" && isAdminOrCompliance && (
        <div>
          {purgeReport && (
            <div
              className="card"
              style={{
                marginBottom: 16,
                background: purgeReport.dryRun ? "#fffbeb" : "#f0fdf4",
                border: `1px solid ${purgeReport.dryRun ? "#fde68a" : "#bbf7d0"}`,
              }}
            >
              <h4 style={{ margin: "0 0 8px" }}>
                {purgeReport.dryRun ? "🔎 Dry Run Result" : "✅ Purge Complete"}
                {" — "}
                {DATA_TYPE_LABELS[purgeReport.dataType]}
              </h4>
              <div
                style={{
                  display: "flex",
                  gap: 24,
                  flexWrap: "wrap",
                  fontSize: 14,
                }}
              >
                <span>
                  Eligible:{" "}
                  <strong>
                    {purgeReport.recordsEligible.toLocaleString()}
                  </strong>
                </span>
                <span>
                  Purged:{" "}
                  <strong>{purgeReport.recordsPurged.toLocaleString()}</strong>
                </span>
                <span>
                  Policy: <strong>{purgeReport.retentionDays} days</strong>
                </span>
              </div>
              <div style={{ marginTop: 6, color: "#6b7280", fontSize: 13 }}>
                {purgeReport.message}
              </div>
            </div>
          )}

          {policies.length === 0 ? (
            <div className="card">
              <div className="empty-state">
                <div className="empty-icon">📋</div>
                <div className="empty-title">No policies configured</div>
                <div className="empty-desc">
                  Restart the backend to seed default policies
                </div>
              </div>
            </div>
          ) : (
            <div
              style={{
                display: "grid",
                gridTemplateColumns: "repeat(auto-fill,minmax(340px,1fr))",
                gap: 16,
              }}
            >
              {policies.map((p) => (
                <div key={p.id} className="card">
                  <div
                    style={{
                      display: "flex",
                      justifyContent: "space-between",
                      alignItems: "flex-start",
                      marginBottom: 10,
                    }}
                  >
                    <div
                      style={{ display: "flex", alignItems: "center", gap: 8 }}
                    >
                      <span style={{ fontSize: 22 }}>
                        {DATA_TYPE_ICONS[p.dataType]}
                      </span>
                      <div>
                        <div style={{ fontWeight: 700, fontSize: 15 }}>
                          {DATA_TYPE_LABELS[p.dataType]}
                        </div>
                        <div
                          style={{ fontSize: 12, color: "var(--text-muted)" }}
                        >
                          {p.description}
                        </div>
                      </div>
                    </div>
                    {isAdmin && (
                      <button
                        className="btn btn-secondary btn-sm"
                        onClick={() => openEdit(p)}
                      >
                        Edit
                      </button>
                    )}
                  </div>

                  <div
                    style={{
                      display: "flex",
                      gap: 10,
                      flexWrap: "wrap",
                      marginBottom: 10,
                    }}
                  >
                    <span
                      style={{
                        background: "#eff6ff",
                        color: "#1d4ed8",
                        borderRadius: 6,
                        padding: "4px 10px",
                        fontSize: 13,
                        fontWeight: 600,
                      }}
                    >
                      📅 {p.retentionDays} days (
                      {(p.retentionDays / 365).toFixed(1)}y)
                    </span>
                    <span
                      style={{
                        borderRadius: 6,
                        padding: "4px 10px",
                        fontSize: 13,
                        fontWeight: 600,
                        background: p.autoPurgeEnabled ? "#f0fdf4" : "#fef9c3",
                        color: p.autoPurgeEnabled ? "#16a34a" : "#854d0e",
                      }}
                    >
                      {p.autoPurgeEnabled
                        ? "🗑️ Auto-purge ON"
                        : "🔒 Manual purge only"}
                    </span>
                  </div>

                  {p.lastPurgeRunAt && (
                    <div
                      style={{
                        fontSize: 12,
                        color: "var(--text-muted)",
                        marginBottom: 8,
                      }}
                    >
                      Last purge: {fmtDateTime(p.lastPurgeRunAt)} —{" "}
                      {(p.lastPurgeCount || 0).toLocaleString()} records
                    </div>
                  )}

                  {isAdmin && (
                    <div style={{ display: "flex", gap: 8, marginTop: 8 }}>
                      <button
                        className="btn btn-secondary btn-sm"
                        disabled={purgingType === p.dataType}
                        onClick={() => runPurge(p.dataType, true)}
                      >
                        🔎 Dry Run
                      </button>
                      <button
                        className="btn btn-danger btn-sm"
                        disabled={
                          !p.autoPurgeEnabled || purgingType === p.dataType
                        }
                        title={
                          !p.autoPurgeEnabled ? "Enable auto-purge first" : ""
                        }
                        onClick={() => {
                          if (
                            window.confirm(
                              `Purge ${DATA_TYPE_LABELS[p.dataType]} records older than ${p.retentionDays} days?\nThis cannot be undone.`,
                            )
                          )
                            runPurge(p.dataType, false);
                        }}
                      >
                        🗑️ Purge Now
                      </button>
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}

          {/* Edit Policy Modal */}
          {editPolicy && (
            <div className="modal-overlay" onClick={() => setEditPolicy(null)}>
              <div
                className="modal"
                onClick={(e) => e.stopPropagation()}
                style={{ maxWidth: 480, width: "95%" }}
              >
                <div className="modal-header">
                  <h2 className="modal-title">
                    Edit Policy — {DATA_TYPE_LABELS[editPolicy.dataType]}
                  </h2>
                  <button
                    className="modal-close"
                    onClick={() => setEditPolicy(null)}
                  >
                    ✕
                  </button>
                </div>
                <div
                  style={{ display: "flex", flexDirection: "column", gap: 14 }}
                >
                  <div>
                    <label className="form-label">
                      Retention Period (days) *
                    </label>
                    <input
                      className="form-control"
                      type="number"
                      min={1}
                      value={policyForm.retentionDays}
                      onChange={(e) =>
                        setPolicyForm((f) => ({
                          ...f,
                          retentionDays: Number(e.target.value),
                        }))
                      }
                    />
                    <div
                      style={{
                        fontSize: 12,
                        color: "var(--text-muted)",
                        marginTop: 4,
                      }}
                    >
                      = {(policyForm.retentionDays / 365).toFixed(1)} years
                    </div>
                  </div>
                  <label
                    style={{
                      display: "flex",
                      alignItems: "center",
                      gap: 10,
                      cursor: "pointer",
                    }}
                  >
                    <input
                      type="checkbox"
                      checked={policyForm.autoPurgeEnabled}
                      onChange={(e) =>
                        setPolicyForm((f) => ({
                          ...f,
                          autoPurgeEnabled: e.target.checked,
                        }))
                      }
                    />
                    <div>
                      <div style={{ fontWeight: 600 }}>Enable Auto-Purge</div>
                      <div style={{ fontSize: 12, color: "var(--text-muted)" }}>
                        Records older than the retention period will be deleted
                        nightly automatically
                      </div>
                    </div>
                  </label>
                  <div>
                    <label className="form-label">
                      Description / Legal Basis
                    </label>
                    <textarea
                      className="form-control"
                      rows={3}
                      value={policyForm.description}
                      onChange={(e) =>
                        setPolicyForm((f) => ({
                          ...f,
                          description: e.target.value,
                        }))
                      }
                    />
                  </div>
                </div>
                <div
                  style={{
                    display: "flex",
                    gap: 10,
                    marginTop: 20,
                    justifyContent: "flex-end",
                  }}
                >
                  <button
                    className="btn btn-secondary"
                    onClick={() => setEditPolicy(null)}
                  >
                    Cancel
                  </button>
                  <button className="btn btn-primary" onClick={savePolicy}>
                    Save Policy
                  </button>
                </div>
              </div>
            </div>
          )}
        </div>
      )}

      {/* ══ TAB: DSR Queue (US16 AC2) ══ */}
      {tab === "dsr" && isAdminOrCompliance && (
        <div>
          <div
            style={{
              display: "flex",
              gap: 10,
              marginBottom: 16,
              flexWrap: "wrap",
            }}
          >
            <select
              className="form-control"
              style={{ width: 170 }}
              value={dsrStatusFilter}
              onChange={(e) => setDsrStatusFilter(e.target.value)}
            >
              <option value="">All statuses</option>
              {["PENDING", "IN_REVIEW", "COMPLETED", "REJECTED", "OVERDUE"].map(
                (s) => (
                  <option key={s} value={s}>
                    {s}
                  </option>
                ),
              )}
            </select>
            <select
              className="form-control"
              style={{ width: 170 }}
              value={dsrTypeFilter}
              onChange={(e) => setDsrTypeFilter(e.target.value)}
            >
              <option value="">All types</option>
              {["ACCESS", "ERASURE", "RECTIFICATION", "PORTABILITY"].map(
                (t) => (
                  <option key={t} value={t}>
                    {t}
                  </option>
                ),
              )}
            </select>
          </div>

          {dsrs.length === 0 ? (
            <div className="card">
              <div className="empty-state">
                <div className="empty-icon">📩</div>
                <div className="empty-title">No DSRs found</div>
                <div className="empty-desc">
                  No data subject requests match the current filters
                </div>
              </div>
            </div>
          ) : (
            <div className="card" style={{ padding: 0 }}>
              <div className="table-wrapper">
                <table>
                  <thead>
                    <tr>
                      <th>Subject</th>
                      <th>Type</th>
                      <th>Status</th>
                      <th>Submitted</th>
                      <th>Due</th>
                      <th>Legal Hold</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {dsrs.map((d) => (
                      <tr
                        key={d.id}
                        style={{
                          background: d.overdue ? "#fff5f5" : undefined,
                        }}
                      >
                        <td>
                          <strong>{d.subjectName}</strong>
                          <div
                            style={{ fontSize: 11, color: "var(--text-muted)" }}
                          >
                            {d.subjectEmail}
                          </div>
                        </td>
                        <td>
                          <Badge
                            label={d.requestType}
                            color={DSR_TYPE_COLOR[d.requestType]}
                          />
                        </td>
                        <td>
                          <Badge
                            label={
                              d.status +
                              (d.overdue && d.status !== "COMPLETED"
                                ? " ⚠️"
                                : "")
                            }
                            color={DSR_STATUS_COLOR[d.status]}
                          />
                        </td>
                        <td style={{ fontSize: 12 }}>
                          {fmtDateTime(d.submittedAt)}
                        </td>
                        <td
                          style={{
                            fontSize: 12,
                            color: d.overdue ? "#dc2626" : undefined,
                            fontWeight: d.overdue ? 700 : 400,
                          }}
                        >
                          {fmtDate(d.dueDate)}
                        </td>
                        <td>
                          {d.legalHold ? (
                            <span style={{ color: "#8b5cf6", fontWeight: 700 }}>
                              🔒 HOLD
                            </span>
                          ) : (
                            <span style={{ color: "var(--text-muted)" }}>
                              —
                            </span>
                          )}
                        </td>
                        <td>
                          <div
                            style={{
                              display: "flex",
                              gap: 4,
                              flexWrap: "wrap",
                            }}
                          >
                            {d.status !== "COMPLETED" &&
                              d.status !== "REJECTED" && (
                                <button
                                  className="btn btn-primary btn-sm"
                                  onClick={() => {
                                    setSelectedDsr(d);
                                    setProcessForm({
                                      status: "COMPLETED",
                                      resolutionNotes: "",
                                    });
                                    setShowExport(false);
                                  }}
                                >
                                  Process
                                </button>
                              )}
                            {isAdmin && (
                              <button
                                className={`btn btn-sm ${d.legalHold ? "btn-danger" : "btn-secondary"}`}
                                onClick={() => toggleLegalHold(d)}
                              >
                                {d.legalHold ? "🔓 Release" : "🔒 Hold"}
                              </button>
                            )}
                            {d.requestType === "ACCESS" && d.exportedData && (
                              <button
                                className="btn btn-secondary btn-sm"
                                onClick={() => {
                                  setSelectedDsr(d);
                                  setShowExport(true);
                                }}
                              >
                                📥 Export
                              </button>
                            )}
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* Process DSR modal */}
          {selectedDsr && !showExport && (
            <div className="modal-overlay" onClick={() => setSelectedDsr(null)}>
              <div
                className="modal"
                onClick={(e) => e.stopPropagation()}
                style={{ maxWidth: 500, width: "95%" }}
              >
                <div className="modal-header">
                  <h2 className="modal-title">
                    Process DSR — {selectedDsr.requestType}
                  </h2>
                  <button
                    className="modal-close"
                    onClick={() => setSelectedDsr(null)}
                  >
                    ✕
                  </button>
                </div>
                <div
                  style={{
                    marginBottom: 14,
                    padding: "10px 14px",
                    background: "var(--bg)",
                    borderRadius: 8,
                    fontSize: 14,
                  }}
                >
                  <strong>{selectedDsr.subjectName}</strong> (
                  {selectedDsr.subjectEmail})<br />
                  {selectedDsr.reason && (
                    <>
                      <em>Reason:</em> {selectedDsr.reason}
                    </>
                  )}
                </div>
                {selectedDsr.requestType === "ERASURE" && (
                  <div
                    style={{
                      background: "#fef2f2",
                      border: "1px solid #fecaca",
                      borderRadius: 8,
                      padding: "10px 14px",
                      marginBottom: 14,
                      fontSize: 13,
                      color: "#dc2626",
                    }}
                  >
                    ⚠️ Approving an ERASURE request will{" "}
                    <strong>permanently anonymise</strong> this user's PII. This
                    cannot be undone.
                  </div>
                )}
                <div
                  style={{ display: "flex", flexDirection: "column", gap: 12 }}
                >
                  <div>
                    <label className="form-label">Decision</label>
                    <select
                      className="form-control"
                      value={processForm.status}
                      onChange={(e) =>
                        setProcessForm((f) => ({
                          ...f,
                          status: e.target.value as DsrStatus,
                        }))
                      }
                    >
                      <option value="COMPLETED">✅ Approve / Complete</option>
                      <option value="REJECTED">❌ Reject</option>
                      <option value="IN_REVIEW">🔄 Mark In Review</option>
                    </select>
                  </div>
                  <div>
                    <label className="form-label">Resolution Notes</label>
                    <textarea
                      className="form-control"
                      rows={3}
                      placeholder="Explain the decision or any actions taken..."
                      value={processForm.resolutionNotes}
                      onChange={(e) =>
                        setProcessForm((f) => ({
                          ...f,
                          resolutionNotes: e.target.value,
                        }))
                      }
                    />
                  </div>
                </div>
                <div
                  style={{
                    display: "flex",
                    gap: 10,
                    marginTop: 20,
                    justifyContent: "flex-end",
                  }}
                >
                  <button
                    className="btn btn-secondary"
                    onClick={() => setSelectedDsr(null)}
                  >
                    Cancel
                  </button>
                  <button className="btn btn-primary" onClick={processDsr}>
                    Confirm
                  </button>
                </div>
              </div>
            </div>
          )}

          {/* Export viewer modal */}
          {showExport && selectedDsr?.exportedData && (
            <div
              className="modal-overlay"
              onClick={() => {
                setShowExport(false);
                setSelectedDsr(null);
              }}
            >
              <div
                className="modal"
                onClick={(e) => e.stopPropagation()}
                style={{ maxWidth: 700, width: "95%" }}
              >
                <div className="modal-header">
                  <h2 className="modal-title">
                    📥 Data Export — {selectedDsr.subjectName}
                  </h2>
                  <button
                    className="modal-close"
                    onClick={() => {
                      setShowExport(false);
                      setSelectedDsr(null);
                    }}
                  >
                    ✕
                  </button>
                </div>
                <pre
                  style={{
                    background: "var(--bg)",
                    borderRadius: 8,
                    padding: 16,
                    fontSize: 12,
                    maxHeight: 400,
                    overflow: "auto",
                    whiteSpace: "pre-wrap",
                  }}
                >
                  {selectedDsr.exportedData}
                </pre>
                <div
                  style={{
                    marginTop: 12,
                    display: "flex",
                    justifyContent: "flex-end",
                  }}
                >
                  <button
                    className="btn btn-primary"
                    onClick={() => {
                      const blob = new Blob([selectedDsr.exportedData!], {
                        type: "application/json",
                      });
                      const url = URL.createObjectURL(blob);
                      const a = document.createElement("a");
                      a.href = url;
                      a.download = `dsr-export-${selectedDsr.subjectUserId}.json`;
                      a.click();
                      URL.revokeObjectURL(url);
                    }}
                  >
                    ⬇ Download JSON
                  </button>
                </div>
              </div>
            </div>
          )}
        </div>
      )}

      {/* ══ TAB: Breach Alerts (US16 AC3) ══ */}
      {tab === "breaches" && isAdminOrCompliance && (
        <div>
          {breaches.length === 0 ? (
            <div className="card">
              <div className="empty-state">
                <div className="empty-icon">✅</div>
                <div className="empty-title">No active breach alerts</div>
                <div className="empty-desc">
                  All data types are within their configured retention periods
                </div>
              </div>
            </div>
          ) : (
            <div style={{ display: "flex", flexDirection: "column", gap: 14 }}>
              {breaches.map((b) => (
                <div
                  key={b.id}
                  className="card"
                  style={{ border: "2px solid #dc2626" }}
                >
                  <div
                    style={{
                      display: "flex",
                      justifyContent: "space-between",
                      alignItems: "flex-start",
                      marginBottom: 10,
                    }}
                  >
                    <div>
                      <div
                        style={{
                          display: "flex",
                          alignItems: "center",
                          gap: 8,
                          marginBottom: 4,
                        }}
                      >
                        <span style={{ fontSize: 20 }}>
                          {DATA_TYPE_ICONS[b.dataType]}
                        </span>
                        <span style={{ fontWeight: 700, fontSize: 16 }}>
                          {DATA_TYPE_LABELS[b.dataType]}
                        </span>
                        <span
                          style={{
                            background: "#fef2f2",
                            color: "#dc2626",
                            borderRadius: 6,
                            padding: "2px 8px",
                            fontSize: 12,
                            fontWeight: 700,
                          }}
                        >
                          ⚠️ BREACH
                        </span>
                      </div>
                      <div style={{ fontSize: 14, color: "#6b7280" }}>
                        {b.description}
                      </div>
                    </div>
                    <div
                      style={{
                        textAlign: "right",
                        fontSize: 12,
                        color: "var(--text-muted)",
                        flexShrink: 0,
                      }}
                    >
                      Detected {fmtDate(b.createdAt)}
                    </div>
                  </div>

                  <div
                    style={{
                      display: "flex",
                      gap: 16,
                      flexWrap: "wrap",
                      marginBottom: 12,
                      fontSize: 14,
                    }}
                  >
                    <span>
                      📊 <strong>{b.recordCount.toLocaleString()}</strong>{" "}
                      records over retention
                    </span>
                    <span>
                      📅 Policy: <strong>{b.policyRetentionDays} days</strong>
                    </span>
                    {b.oldestRecordDate && (
                      <span>
                        🕰️ Oldest:{" "}
                        <strong>{fmtDate(b.oldestRecordDate)}</strong>
                      </span>
                    )}
                  </div>

                  {resolvingId === b.id ? (
                    <div style={{ display: "flex", gap: 10, flexWrap: "wrap" }}>
                      <input
                        className="form-control"
                        style={{ flex: 1 }}
                        placeholder="Describe resolution action..."
                        value={resolveForm}
                        onChange={(e) => setResolveForm(e.target.value)}
                      />
                      <button
                        className="btn btn-success btn-sm"
                        onClick={() => resolveAlert(b.id)}
                      >
                        Confirm
                      </button>
                      <button
                        className="btn btn-secondary btn-sm"
                        onClick={() => setResolvingId(null)}
                      >
                        Cancel
                      </button>
                    </div>
                  ) : (
                    <div style={{ display: "flex", gap: 8 }}>
                      <button
                        className="btn btn-success btn-sm"
                        onClick={() => {
                          setResolvingId(b.id);
                          setResolveForm("");
                        }}
                      >
                        ✅ Mark Resolved
                      </button>
                      {isAdmin && (
                        <button
                          className="btn btn-danger btn-sm"
                          onClick={() => {
                            if (
                              window.confirm(
                                `Run purge for ${DATA_TYPE_LABELS[b.dataType]}?`,
                              )
                            )
                              runPurge(b.dataType, false);
                          }}
                        >
                          🗑️ Purge Now
                        </button>
                      )}
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {/* ══ TAB: My Privacy Rights (US16 AC2 — self-service for all users) ══ */}
      {tab === "my-dsr" && (
        <div>
          <div
            className="card"
            style={{
              marginBottom: 16,
              background: "#eff6ff",
              border: "1px solid #bfdbfe",
            }}
          >
            <h3 style={{ margin: "0 0 8px", color: "#1d4ed8" }}>
              🔐 Your Privacy Rights
            </h3>
            <p
              style={{
                margin: 0,
                fontSize: 14,
                color: "#374151",
                lineHeight: 1.7,
              }}
            >
              Under data protection law you have the right to{" "}
              <strong>access</strong> all data we hold about you, request{" "}
              <strong>erasure</strong> of your personal information, ask us to{" "}
              <strong>rectify</strong> incorrect data, and receive your data in
              a portable format. We will respond within 30 days.
            </p>
          </div>

          {showNewDsr && (
            <div className="card" style={{ marginBottom: 16 }}>
              <h3 style={{ margin: "0 0 14px" }}>Submit a Privacy Request</h3>
              <div
                style={{ display: "flex", flexDirection: "column", gap: 12 }}
              >
                <div>
                  <label className="form-label">Request Type *</label>
                  <select
                    className="form-control"
                    value={newDsrForm.requestType}
                    onChange={(e) =>
                      setNewDsrForm((f) => ({
                        ...f,
                        requestType: e.target.value as DsrType,
                      }))
                    }
                  >
                    <option value="ACCESS">
                      📋 Access — I want to see all data you hold about me
                    </option>
                    <option value="ERASURE">
                      🗑️ Erasure — I want my personal data deleted
                    </option>
                    <option value="RECTIFICATION">
                      ✏️ Rectification — I want to correct inaccurate data
                    </option>
                    <option value="PORTABILITY">
                      📦 Portability — I want my data in a machine-readable
                      format
                    </option>
                  </select>
                </div>
                {newDsrForm.requestType === "ERASURE" && (
                  <div
                    style={{
                      background: "#fef2f2",
                      border: "1px solid #fecaca",
                      borderRadius: 8,
                      padding: "10px 14px",
                      fontSize: 13,
                      color: "#dc2626",
                    }}
                  >
                    ⚠️ Requesting erasure will remove your personal information
                    from the platform. Training completion records may be
                    retained for legal purposes but will be anonymised.
                  </div>
                )}
                <div>
                  <label className="form-label">
                    Reason{" "}
                    <span
                      style={{ color: "var(--text-muted)", fontWeight: 400 }}
                    >
                      (optional)
                    </span>
                  </label>
                  <textarea
                    className="form-control"
                    rows={3}
                    placeholder="Briefly explain your request..."
                    value={newDsrForm.reason}
                    onChange={(e) =>
                      setNewDsrForm((f) => ({ ...f, reason: e.target.value }))
                    }
                  />
                </div>
              </div>
              <div style={{ display: "flex", gap: 10, marginTop: 14 }}>
                <button
                  className="btn btn-secondary"
                  onClick={() => setShowNewDsr(false)}
                >
                  Cancel
                </button>
                <button className="btn btn-primary" onClick={submitMyDsr}>
                  Submit Request
                </button>
              </div>
            </div>
          )}

          {myDsrs.length === 0 ? (
            <div className="card">
              <div className="empty-state">
                <div className="empty-icon">📩</div>
                <div className="empty-title">No requests submitted yet</div>
                <div className="empty-desc">
                  Click "Submit Privacy Request" above to get started
                </div>
              </div>
            </div>
          ) : (
            <div style={{ display: "flex", flexDirection: "column", gap: 12 }}>
              {myDsrs.map((d) => (
                <div key={d.id} className="card">
                  <div
                    style={{
                      display: "flex",
                      justifyContent: "space-between",
                      alignItems: "flex-start",
                      flexWrap: "wrap",
                      gap: 8,
                    }}
                  >
                    <div>
                      <div
                        style={{
                          display: "flex",
                          gap: 8,
                          alignItems: "center",
                          marginBottom: 6,
                        }}
                      >
                        <Badge
                          label={d.requestType}
                          color={DSR_TYPE_COLOR[d.requestType]}
                        />
                        <Badge
                          label={d.status}
                          color={DSR_STATUS_COLOR[d.status]}
                        />
                        {d.legalHold && (
                          <Badge label="🔒 LEGAL HOLD" color="#8b5cf6" />
                        )}
                      </div>
                      {d.reason && (
                        <div
                          style={{ fontSize: 13, color: "var(--text-muted)" }}
                        >
                          {d.reason}
                        </div>
                      )}
                    </div>
                    <div
                      style={{
                        fontSize: 12,
                        color: "var(--text-muted)",
                        textAlign: "right",
                      }}
                    >
                      <div>Submitted: {fmtDate(d.submittedAt)}</div>
                      <div style={{ color: d.overdue ? "#dc2626" : undefined }}>
                        Due: {fmtDate(d.dueDate)}
                        {d.overdue && " ⚠️"}
                      </div>
                    </div>
                  </div>
                  {d.resolutionNotes && (
                    <div
                      style={{
                        marginTop: 8,
                        padding: "8px 12px",
                        background: "var(--bg)",
                        borderRadius: 6,
                        fontSize: 13,
                      }}
                    >
                      <strong>Response:</strong> {d.resolutionNotes}
                      {d.processedAt && (
                        <div
                          style={{
                            fontSize: 11,
                            color: "var(--text-muted)",
                            marginTop: 2,
                          }}
                        >
                          Processed {fmtDateTime(d.processedAt)}
                        </div>
                      )}
                    </div>
                  )}
                  {d.requestType === "ACCESS" &&
                    d.exportedData &&
                    d.status === "COMPLETED" && (
                      <button
                        className="btn btn-primary btn-sm"
                        style={{ marginTop: 10, width: "fit-content" }}
                        onClick={() => {
                          const blob = new Blob([d.exportedData!], {
                            type: "application/json",
                          });
                          const url = URL.createObjectURL(blob);
                          const a = document.createElement("a");
                          a.href = url;
                          a.download = "my-data-export.json";
                          a.click();
                          URL.revokeObjectURL(url);
                        }}
                      >
                        ⬇ Download My Data
                      </button>
                    )}
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default DataPrivacy;
