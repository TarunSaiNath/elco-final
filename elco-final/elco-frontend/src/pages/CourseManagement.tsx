import React, { useEffect, useState, useCallback } from "react";
import {
  courseApi,
  CourseVersionDTO,
  CreateCourseRequest,
} from "../api/courseApi";
import { ApiResponse, Course } from "../types";
import { useAuth } from "../context/AuthContext";

// ── helpers ───────────────────────────────────────────────────────────────────
const fmtDate = (d?: string) =>
  d
    ? new Date(d).toLocaleDateString("en-US", {
        month: "short",
        day: "numeric",
        year: "numeric",
      })
    : "—";
const fmtDateTime = (d?: string) =>
  d
    ? new Date(d).toLocaleString("en-US", {
        month: "short",
        day: "numeric",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit",
      })
    : "—";

const STATUS_COLOR: Record<string, string> = {
  DRAFT: "#888",
  UNDER_REVIEW: "#BA7517",
  PUBLISHED: "#1D9E75",
  ARCHIVED: "#E24B4A",
};
const STATUS_BG: Record<string, string> = {
  DRAFT: "#f0f0f0",
  UNDER_REVIEW: "#FAEEDA",
  PUBLISHED: "#E1F5EE",
  ARCHIVED: "#FCEBEB",
};

function StatusBadge({ status }: { status: string }) {
  return (
    <span
      style={{
        fontSize: 11,
        fontWeight: 700,
        padding: "2px 9px",
        borderRadius: 100,
        background: STATUS_BG[status] ?? "#eee",
        color: STATUS_COLOR[status] ?? "#333",
      }}
    >
      {status?.replace("_", " ")}
    </span>
  );
}
// ─────────────────────────────────────────────────────────────────────────────

type Tab = "all" | "review-inbox" | "create";
type Panel = null | { courseId: number; type: "history" | "review" | "edit" };

const EMPTY_FORM: CreateCourseRequest = {
  title: "",
  category: "",
  durationHours: 1,
  description: "",
  contentUrl: "",
  cost: 0,
  mandatory: false,
};

const CourseManagement: React.FC = () => {
  const { user } = useAuth();
  const isAdmin = user?.roles?.includes("ROLE_ADMIN") ?? false;

  const [tab, setTab] = useState<Tab>("all");
  const [courses, setCourses] = useState<Course[]>([]);
  const [inbox, setInbox] = useState<Course[]>([]);
  const [loading, setLoading] = useState(true);
  const [panel, setPanel] = useState<Panel>(null);

  // Version history state
  const [history, setHistory] = useState<CourseVersionDTO[]>([]);
  const [histLoading, setHistLoading] = useState(false);

  // Review panel state
  const [reviewApproved, setReviewApproved] = useState(true);
  const [reviewNotes, setReviewNotes] = useState("");
  const [reviewLoading, setReviewLoading] = useState(false);
  const [reviewMsg, setReviewMsg] = useState("");

  // Create form state
  const [form, setForm] = useState<CreateCourseRequest>(EMPTY_FORM);
  const [creating, setCreating] = useState(false);
  const [createMsg, setCreateMsg] = useState("");
  const [createErr, setCreateErr] = useState("");

  // Action feedback per course row
  const [rowMsg, setRowMsg] = useState<Record<number, string>>({});

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const [allRes, inboxRes] = await Promise.all([
        courseApi.getAllAdmin(),
        isAdmin
          ? courseApi.getUnderReview()
          : Promise.resolve({ success: true, data: [] }),
      ]);
      if (allRes.success) setCourses(allRes.data);
      if (inboxRes.success) setInbox((inboxRes as any).data);
    } finally {
      setLoading(false);
    }
  }, [isAdmin]);

  useEffect(() => {
    load();
  }, [load]);

  const openHistory = async (courseId: number) => {
    setPanel({ courseId, type: "history" });
    setHistLoading(true);
    setHistory([]);
    try {
      const res = await courseApi.getVersionHistory(courseId);
      if (res.success) setHistory(res.data);
    } finally {
      setHistLoading(false);
    }
  };

  const openReview = (courseId: number) => {
    setPanel({ courseId, type: "review" });
    setReviewApproved(true);
    setReviewNotes("");
    setReviewMsg("");
  };

  const handleReview = async () => {
    if (!panel) return;
    setReviewLoading(true);
    try {
      const res = await courseApi.review(panel.courseId, {
        approved: reviewApproved,
        reviewNotes,
      });
      if (res.success) {
        setReviewMsg(
          reviewApproved
            ? "✅ Course approved and published!"
            : "↩️ Course rejected back to DRAFT.",
        );
        load();
      }
    } catch (e: any) {
      setReviewMsg("❌ " + (e.response?.data?.error ?? "Action failed"));
    } finally {
      setReviewLoading(false);
    }
  };

  const handleRowAction = async (
    courseId: number,
    action: "submitForReview" | "publish" | "archive" | "rollback",
    extra?: number,
  ) => {
    setRowMsg((m) => ({ ...m, [courseId]: "" }));
    try {
      let res: ApiResponse<Course>;
      if (action === "submitForReview")
        res = await courseApi.submitForReview(courseId);
      else if (action === "publish") res = await courseApi.publish(courseId);
      else if (action === "archive") res = await courseApi.archive(courseId);
      else res = await courseApi.rollback(courseId, extra!);
      if (res.success) {
        setRowMsg((m) => ({ ...m, [courseId]: res.message ?? "Done" }));
        load();
      }
    } catch (e: any) {
      setRowMsg((m) => ({
        ...m,
        [courseId]: "❌ " + (e.response?.data?.error ?? "Failed"),
      }));
    }
  };

  const handleRollback = async (courseId: number, vNum: number) => {
    if (
      !window.confirm(
        `Roll back to version ${vNum}? The course will return to DRAFT status.`,
      )
    )
      return;
    await handleRowAction(courseId, "rollback", vNum);
    setPanel(null);
    load();
  };

  const handleCreate = async () => {
    if (!form.title || !form.category || !form.durationHours) {
      setCreateErr("Title, category, and duration are required.");
      return;
    }
    setCreating(true);
    setCreateMsg("");
    setCreateErr("");
    try {
      const res = await courseApi.create(form);
      if (res.success) {
        setCreateMsg(
          "✅ Course created as DRAFT! Submit it for review when ready.",
        );
        setForm(EMPTY_FORM);
        load();
      }
    } catch (e: any) {
      setCreateErr("❌ " + (e.response?.data?.error ?? "Creation failed"));
    } finally {
      setCreating(false);
    }
  };

  if (loading)
    return (
      <div className="loading-container">
        <div className="spinner"></div>
      </div>
    );

  const displayedCourses = tab === "review-inbox" ? inbox : courses;

  return (
    <div>
      {/* ── Header ─────────────────────────────────────────────────────── */}
      <div className="page-header">
        <div>
          <h1 className="page-title">Course Management</h1>
          <p className="page-subtitle">
            Lifecycle: Draft → Review → Published → Archived &nbsp;|&nbsp;
            Version history &amp; rollback
          </p>
        </div>
      </div>

      {/* ── Tabs ───────────────────────────────────────────────────────── */}
      <div
        style={{
          display: "flex",
          gap: 4,
          borderBottom: "2px solid var(--gray-200)",
          marginBottom: 24,
        }}
      >
        {(
          [
            ["all", `📋 All Courses (${courses.length})`],
            ["review-inbox", `🔍 Review Inbox (${inbox.length})`],
            ["create", "➕ Create Course"],
          ] as [Tab, string][]
        ).map(([t, label]) => (
          <button
            key={t}
            onClick={() => {
              setTab(t);
              setPanel(null);
            }}
            style={{
              background: "none",
              border: "none",
              cursor: "pointer",
              padding: "10px 18px",
              fontSize: 14,
              fontWeight: 600,
              borderBottom:
                tab === t
                  ? "3px solid var(--primary)"
                  : "3px solid transparent",
              color: tab === t ? "var(--primary)" : "var(--gray-500)",
            }}
          >
            {label}
          </button>
        ))}
      </div>

      {/* ─────────────────── TAB: ALL COURSES + INBOX ───────────────────── */}
      {(tab === "all" || tab === "review-inbox") && (
        <div
          style={{
            display: "grid",
            gridTemplateColumns: panel ? "1fr 420px" : "1fr",
            gap: 20,
          }}
        >
          {/* Course table */}
          <div>
            {tab === "review-inbox" && inbox.length === 0 && (
              <div className="empty-state">
                <div className="empty-icon">✅</div>
                <div className="empty-title">Review inbox is empty</div>
                <div className="empty-desc">
                  No courses are waiting for approval.
                </div>
              </div>
            )}
            {displayedCourses.length > 0 && (
              <div className="table-wrapper">
                <table>
                  <thead>
                    <tr>
                      <th>Course</th>
                      <th>Status</th>
                      <th>Version</th>
                      <th>EOL Date</th>
                      <th>Review Notes</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {displayedCourses.map((c) => (
                      <React.Fragment key={c.id}>
                        <tr>
                          <td>
                            <div style={{ fontWeight: 600 }}>{c.title}</div>
                            <div
                              style={{ fontSize: 11, color: "var(--gray-400)" }}
                            >
                              {c.category} · {c.durationHours}h · by{" "}
                              {c.createdBy ?? c.instructorName ?? "—"}
                            </div>
                          </td>
                          <td>
                            <StatusBadge status={c.status as string} />
                          </td>
                          <td style={{ fontSize: 12 }}>
                            {(c as any).currentVersionNumber > 0
                              ? `v${(c as any).currentVersionNumber}`
                              : "—"}
                          </td>
                          <td
                            style={{
                              fontSize: 12,
                              color: (c as any).endOfLifeDate
                                ? "#E24B4A"
                                : "inherit",
                            }}
                          >
                            {(c as any).endOfLifeDate
                              ? fmtDate((c as any).endOfLifeDate)
                              : "—"}
                          </td>
                          <td
                            style={{
                              fontSize: 11,
                              color: "var(--gray-500)",
                              maxWidth: 180,
                              wordBreak: "break-word",
                            }}
                          >
                            {(c as any).reviewNotes ? (
                              <span>💬 {(c as any).reviewNotes}</span>
                            ) : (
                              "—"
                            )}
                          </td>
                          <td>
                            <div
                              style={{
                                display: "flex",
                                gap: 5,
                                flexWrap: "wrap",
                              }}
                            >
                              {/* History button — always visible */}
                              <button
                                className="btn btn-secondary btn-sm"
                                onClick={() => openHistory(c.id)}
                              >
                                📜 History
                              </button>

                              {/* Submit for review — DRAFT only */}
                              {c.status === "DRAFT" && (
                                <button
                                  className="btn btn-primary btn-sm"
                                  onClick={() =>
                                    handleRowAction(c.id, "submitForReview")
                                  }
                                >
                                  Submit
                                </button>
                              )}

                              {/* Admin: approve/reject — UNDER_REVIEW only */}
                              {isAdmin && c.status === "UNDER_REVIEW" && (
                                <button
                                  className="btn btn-sm"
                                  style={{
                                    background: "#1D9E75",
                                    color: "#fff",
                                    border: "none",
                                  }}
                                  onClick={() => openReview(c.id)}
                                >
                                  Review
                                </button>
                              )}

                              {/* Admin: direct publish */}
                              {isAdmin &&
                                c.status !== "PUBLISHED" &&
                                c.status !== "ARCHIVED" && (
                                  <button
                                    className="btn btn-sm"
                                    style={{
                                      background: "var(--primary)",
                                      color: "#fff",
                                      border: "none",
                                    }}
                                    onClick={() =>
                                      handleRowAction(c.id, "publish")
                                    }
                                  >
                                    Publish
                                  </button>
                                )}

                              {/* Archive */}
                              {isAdmin && c.status !== "ARCHIVED" && (
                                <button
                                  className="btn btn-sm"
                                  style={{
                                    background: "#E24B4A",
                                    color: "#fff",
                                    border: "none",
                                  }}
                                  onClick={() =>
                                    handleRowAction(c.id, "archive")
                                  }
                                >
                                  Archive
                                </button>
                              )}
                            </div>

                            {rowMsg[c.id] && (
                              <div
                                style={{
                                  fontSize: 11,
                                  marginTop: 5,
                                  color: rowMsg[c.id].startsWith("❌")
                                    ? "#E24B4A"
                                    : "#1D9E75",
                                }}
                              >
                                {rowMsg[c.id]}
                              </div>
                            )}
                          </td>
                        </tr>
                      </React.Fragment>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          {/* ── Side panel: version history ─────────────────────────────── */}
          {panel?.type === "history" && (
            <div
              className="card"
              style={{ position: "sticky", top: 80, alignSelf: "start" }}
            >
              <div
                style={{
                  display: "flex",
                  justifyContent: "space-between",
                  alignItems: "center",
                  marginBottom: 14,
                }}
              >
                <h3 style={{ fontSize: 15, margin: 0 }}>📜 Version History</h3>
                <button
                  className="btn btn-secondary btn-sm"
                  onClick={() => setPanel(null)}
                >
                  ✕
                </button>
              </div>

              {histLoading ? (
                <div className="loading-container" style={{ minHeight: 80 }}>
                  <div className="spinner"></div>
                </div>
              ) : history.length === 0 ? (
                <p style={{ color: "var(--gray-400)", fontSize: 13 }}>
                  No version history yet.
                </p>
              ) : (
                <div style={{ maxHeight: "70vh", overflowY: "auto" }}>
                  {history.map((v, idx) => (
                    <div
                      key={v.id}
                      style={{
                        borderBottom:
                          idx < history.length - 1
                            ? "1px solid var(--gray-100)"
                            : "none",
                        paddingBottom: 14,
                        marginBottom: 14,
                      }}
                    >
                      {/* Version header */}
                      <div
                        style={{
                          display: "flex",
                          justifyContent: "space-between",
                          alignItems: "center",
                        }}
                      >
                        <div
                          style={{
                            display: "flex",
                            gap: 6,
                            alignItems: "center",
                          }}
                        >
                          <span style={{ fontWeight: 700, fontSize: 13 }}>
                            v{v.versionNumber}
                          </span>
                          <StatusBadge status={v.status ?? ""} />
                          {idx === 0 && (
                            <span
                              style={{
                                fontSize: 10,
                                background: "#E6F1FB",
                                color: "#185FA5",
                                padding: "1px 6px",
                                borderRadius: 100,
                              }}
                            >
                              LATEST
                            </span>
                          )}
                        </div>
                        {/* Rollback button — not on latest */}
                        {isAdmin && idx > 0 && (
                          <button
                            className="btn btn-secondary btn-sm"
                            style={{ fontSize: 11 }}
                            onClick={() =>
                              handleRollback(panel.courseId, v.versionNumber)
                            }
                          >
                            ↩ Rollback
                          </button>
                        )}
                      </div>

                      <div
                        style={{
                          fontSize: 11,
                          color: "var(--gray-400)",
                          margin: "4px 0",
                        }}
                      >
                        {fmtDateTime(v.createdAt)} by{" "}
                        <strong>{v.savedBy}</strong>
                      </div>

                      {v.changeNote && (
                        <div
                          style={{
                            fontSize: 12,
                            color: "var(--gray-600)",
                            fontStyle: "italic",
                            marginBottom: 6,
                          }}
                        >
                          "{v.changeNote}"
                        </div>
                      )}

                      {/* Diff */}
                      {v.diffSummary &&
                        v.diffSummary !== "Initial version" &&
                        v.diffSummary !== "No changes detected" && (
                          <div
                            style={{
                              background: "#f8f9fa",
                              border: "1px solid var(--gray-200)",
                              borderRadius: 6,
                              padding: "7px 10px",
                            }}
                          >
                            <div
                              style={{
                                fontSize: 10,
                                fontWeight: 700,
                                color: "var(--gray-500)",
                                textTransform: "uppercase",
                                letterSpacing: 0.5,
                                marginBottom: 4,
                              }}
                            >
                              Changes
                            </div>
                            {v.diffSummary.split("\n").map((line, i) => (
                              <div
                                key={i}
                                style={{
                                  fontSize: 11,
                                  fontFamily: "monospace",
                                  color: "#333",
                                  lineHeight: 1.6,
                                }}
                              >
                                {line}
                              </div>
                            ))}
                          </div>
                        )}
                      {v.diffSummary === "Initial version" && (
                        <div style={{ fontSize: 11, color: "var(--gray-400)" }}>
                          Initial version
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}

          {/* ── Side panel: review action ────────────────────────────────── */}
          {panel?.type === "review" && (
            <div
              className="card"
              style={{ position: "sticky", top: 80, alignSelf: "start" }}
            >
              <div
                style={{
                  display: "flex",
                  justifyContent: "space-between",
                  alignItems: "center",
                  marginBottom: 16,
                }}
              >
                <h3 style={{ fontSize: 15, margin: 0 }}>🔍 Review Course</h3>
                <button
                  className="btn btn-secondary btn-sm"
                  onClick={() => setPanel(null)}
                >
                  ✕
                </button>
              </div>

              <div
                style={{
                  display: "flex",
                  gap: 0,
                  marginBottom: 14,
                  borderRadius: 8,
                  overflow: "hidden",
                  border: "1.5px solid var(--gray-200)",
                }}
              >
                {[
                  { label: "✅ Approve", val: true },
                  { label: "↩ Reject", val: false },
                ].map((opt) => (
                  <button
                    key={String(opt.val)}
                    onClick={() => setReviewApproved(opt.val)}
                    style={{
                      flex: 1,
                      padding: "10px 0",
                      border: "none",
                      cursor: "pointer",
                      fontSize: 13,
                      fontWeight: 600,
                      background:
                        reviewApproved === opt.val
                          ? opt.val
                            ? "#1D9E75"
                            : "#E24B4A"
                          : "white",
                      color:
                        reviewApproved === opt.val
                          ? "white"
                          : "var(--gray-500)",
                      transition: "all 0.15s",
                    }}
                  >
                    {opt.label}
                  </button>
                ))}
              </div>

              <label>
                <div style={{ fontSize: 13, fontWeight: 600, marginBottom: 5 }}>
                  {reviewApproved
                    ? "Approval Notes (optional)"
                    : "Rejection Reason (required)"}
                </div>
                <textarea
                  className="form-control"
                  rows={4}
                  placeholder={
                    reviewApproved
                      ? "e.g. Looks great, approved for publishing."
                      : "e.g. Please add learning objectives and fix the broken video link."
                  }
                  value={reviewNotes}
                  onChange={(e) => setReviewNotes(e.target.value)}
                />
              </label>

              {!reviewApproved && !reviewNotes.trim() && (
                <div style={{ fontSize: 12, color: "#E24B4A", marginTop: 6 }}>
                  ⚠️ A rejection reason is required so the curator knows what to
                  fix.
                </div>
              )}

              {reviewMsg && (
                <div
                  className={`alert alert-${reviewMsg.startsWith("❌") ? "danger" : "success"}`}
                  style={{ marginTop: 10, marginBottom: 0 }}
                >
                  {reviewMsg}
                </div>
              )}

              <button
                className="btn btn-primary"
                style={{
                  width: "100%",
                  marginTop: 14,
                  background: reviewApproved ? "#1D9E75" : "#E24B4A",
                }}
                onClick={handleReview}
                disabled={
                  reviewLoading || (!reviewApproved && !reviewNotes.trim())
                }
              >
                {reviewLoading
                  ? "Saving…"
                  : reviewApproved
                    ? "✅ Approve & Publish"
                    : "↩ Reject to DRAFT"}
              </button>
            </div>
          )}
        </div>
      )}

      {/* ─────────────────────── TAB: CREATE COURSE ────────────────────── */}
      {tab === "create" && (
        <div style={{ maxWidth: 600 }}>
          <div className="card">
            <h3 style={{ fontSize: 16, marginBottom: 20 }}>
              Create New Course
            </h3>
            <p
              style={{
                fontSize: 13,
                color: "var(--gray-500)",
                marginBottom: 20,
              }}
            >
              New courses start as <strong>DRAFT</strong>. Submit for review
              when ready — an admin will approve or reject with notes.
            </p>

            <div style={{ display: "flex", flexDirection: "column", gap: 14 }}>
              <label>
                <div style={{ fontSize: 13, fontWeight: 600, marginBottom: 5 }}>
                  Title <span style={{ color: "#E24B4A" }}>*</span>
                </div>
                <input
                  className="form-control"
                  placeholder="e.g. Advanced Python for Data Engineers"
                  value={form.title}
                  onChange={(e) => setForm({ ...form, title: e.target.value })}
                />
              </label>

              <label>
                <div style={{ fontSize: 13, fontWeight: 600, marginBottom: 5 }}>
                  Description
                </div>
                <textarea
                  className="form-control"
                  rows={3}
                  placeholder="What will learners gain from this course?"
                  value={form.description ?? ""}
                  onChange={(e) =>
                    setForm({ ...form, description: e.target.value })
                  }
                />
              </label>

              <div
                style={{
                  display: "grid",
                  gridTemplateColumns: "1fr 1fr",
                  gap: 12,
                }}
              >
                <label>
                  <div
                    style={{ fontSize: 13, fontWeight: 600, marginBottom: 5 }}
                  >
                    Category <span style={{ color: "#E24B4A" }}>*</span>
                  </div>
                  <input
                    className="form-control"
                    placeholder="e.g. Technical"
                    value={form.category}
                    onChange={(e) =>
                      setForm({ ...form, category: e.target.value })
                    }
                  />
                </label>
                <label>
                  <div
                    style={{ fontSize: 13, fontWeight: 600, marginBottom: 5 }}
                  >
                    Duration (hours) <span style={{ color: "#E24B4A" }}>*</span>
                  </div>
                  <input
                    className="form-control"
                    type="number"
                    min={1}
                    value={form.durationHours}
                    onChange={(e) =>
                      setForm({
                        ...form,
                        durationHours: Number(e.target.value),
                      })
                    }
                  />
                </label>
              </div>

              <div
                style={{
                  display: "grid",
                  gridTemplateColumns: "1fr 1fr",
                  gap: 12,
                }}
              >
                <label>
                  <div
                    style={{ fontSize: 13, fontWeight: 600, marginBottom: 5 }}
                  >
                    Cost ($)
                  </div>
                  <input
                    className="form-control"
                    type="number"
                    min={0}
                    value={form.cost ?? 0}
                    onChange={(e) =>
                      setForm({ ...form, cost: Number(e.target.value) })
                    }
                  />
                </label>
                <label>
                  <div
                    style={{ fontSize: 13, fontWeight: 600, marginBottom: 5 }}
                  >
                    Content URL
                  </div>
                  <input
                    className="form-control"
                    placeholder="https://..."
                    value={form.contentUrl ?? ""}
                    onChange={(e) =>
                      setForm({ ...form, contentUrl: e.target.value })
                    }
                  />
                </label>
              </div>

              {/* End-of-life date — US07 Deprecation */}
              <label>
                <div style={{ fontSize: 13, fontWeight: 600, marginBottom: 5 }}>
                  End-of-Life Date
                  <span
                    style={{
                      fontSize: 11,
                      color: "var(--gray-400)",
                      fontWeight: 400,
                      marginLeft: 6,
                    }}
                  >
                    (auto-archives on this date)
                  </span>
                </div>
                <input
                  className="form-control"
                  type="date"
                  value={form.endOfLifeDate ?? ""}
                  onChange={(e) =>
                    setForm({
                      ...form,
                      endOfLifeDate: e.target.value || undefined,
                    })
                  }
                />
              </label>

              {/* Change note */}
              <label>
                <div style={{ fontSize: 13, fontWeight: 600, marginBottom: 5 }}>
                  Change Note
                  <span
                    style={{
                      fontSize: 11,
                      color: "var(--gray-400)",
                      fontWeight: 400,
                      marginLeft: 6,
                    }}
                  >
                    (appears in version history)
                  </span>
                </div>
                <input
                  className="form-control"
                  placeholder="e.g. Initial draft — added overview and objectives"
                  value={form.changeNote ?? ""}
                  onChange={(e) =>
                    setForm({ ...form, changeNote: e.target.value })
                  }
                />
              </label>

              <label
                style={{
                  display: "flex",
                  alignItems: "center",
                  gap: 8,
                  cursor: "pointer",
                }}
              >
                <input
                  type="checkbox"
                  checked={form.mandatory ?? false}
                  onChange={(e) =>
                    setForm({ ...form, mandatory: e.target.checked })
                  }
                />
                <span style={{ fontSize: 13, fontWeight: 500 }}>
                  Mandatory training course
                </span>
              </label>

              {/* Workflow reminder */}
              <div
                style={{
                  background: "#E6F1FB",
                  borderRadius: 8,
                  padding: "10px 14px",
                  fontSize: 12,
                  color: "#185FA5",
                }}
              >
                ℹ️ After creating, the course starts as <strong>DRAFT</strong>.
                Use the <strong>Submit</strong> button in the course table to
                send it to an admin for review. An admin will then{" "}
                <strong>Approve</strong> (→ PUBLISHED) or{" "}
                <strong>Reject</strong> (→ DRAFT with notes).
              </div>

              {createMsg && (
                <div
                  className="alert alert-success"
                  style={{ marginBottom: 0 }}
                >
                  {createMsg}
                </div>
              )}
              {createErr && (
                <div className="alert alert-danger" style={{ marginBottom: 0 }}>
                  {createErr}
                </div>
              )}

              <button
                className="btn btn-primary"
                onClick={handleCreate}
                disabled={creating}
              >
                {creating ? "Creating…" : "✓ Create Course (DRAFT)"}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default CourseManagement;
