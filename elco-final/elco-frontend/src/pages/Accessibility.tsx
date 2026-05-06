import React, { useEffect, useState, useCallback } from 'react';
import { accessibilityApi } from '../api/accessibilityApi';
import { useAuth } from '../context/AuthContext';
import {
  AccessibilitySummary, WcagCheckResult, RunWcagCheckRequest,
  AlternativeFormat, AddAlternativeFormatRequest,
  AccessibilityCaseRequest, AccessibilityCheckStatus,
  AlternativeFormatType,
} from '../types';

// ── Helpers ───────────────────────────────────────────────────────────────────
const fmtDate = (s?: string) =>
  s ? new Date(s).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) : '—';

const STATUS_CFG: Record<AccessibilityCheckStatus, { color: string; bg: string; icon: string }> = {
  PASS:        { color: '#16a34a', bg: '#f0fdf4', icon: '✅' },
  FAIL:        { color: '#dc2626', bg: '#fef2f2', icon: '❌' },
  WARNING:     { color: '#d97706', bg: '#fffbeb', icon: '⚠️' },
  NOT_CHECKED: { color: '#6b7280', bg: '#f9fafb', icon: '⬜' },
};

const FORMAT_LABELS: Record<AlternativeFormatType, string> = {
  TRANSCRIPT:        '📄 Transcript',
  CLOSED_CAPTIONS:   '💬 Closed Captions',
  AUDIO_DESCRIPTION: '🔊 Audio Description',
  BRAILLE_READY:     '⠿ Braille / Screen Reader',
  EASY_READ:         '📖 Easy Read',
  SIGN_LANGUAGE:     '🤟 Sign Language',
};

const ISSUE_CATEGORIES = [
  { value: 'MISSING_CAPTIONS',    label: '💬 Missing Captions' },
  { value: 'MISSING_TRANSCRIPT',  label: '📄 Missing Transcript' },
  { value: 'SCREEN_READER_ISSUE', label: '🖥️ Screen Reader Issue' },
  { value: 'COLOUR_CONTRAST',     label: '🎨 Colour Contrast' },
  { value: 'KEYBOARD_NAVIGATION', label: '⌨️ Keyboard Navigation' },
  { value: 'ALT_TEXT_MISSING',    label: '🖼️ Missing Alt Text' },
  { value: 'AUDIO_DESCRIPTION',   label: '🔊 Audio Description' },
  { value: 'LANGUAGE_ISSUE',      label: '🌐 Language / Reading Level' },
];

const WCAG_CRITERIA: { field: keyof RunWcagCheckRequest; label: string; principle: string; level: string }[] = [
  { field: 'checkAltText',           label: '1.1 Text Alternatives',    principle: 'Perceivable',     level: 'A' },
  { field: 'checkCaptions',          label: '1.2 Captions',             principle: 'Perceivable',     level: 'A' },
  { field: 'checkTranscript',        label: '1.2 Transcripts',          principle: 'Perceivable',     level: 'A' },
  { field: 'checkColourContrast',    label: '1.4 Colour Contrast 4.5:1',principle: 'Perceivable',     level: 'AA' },
  { field: 'checkAdaptableContent',  label: '1.3 Adaptable Content',    principle: 'Perceivable',     level: 'A' },
  { field: 'checkKeyboardAccess',    label: '2.1 Keyboard Accessible',  principle: 'Operable',        level: 'A' },
  { field: 'checkPageTitles',        label: '2.4 Page Titles',          principle: 'Operable',        level: 'A' },
  { field: 'checkLanguageDeclared',  label: '3.1 Language of Page',     principle: 'Understandable',  level: 'A' },
  { field: 'checkAssistiveTechCompat',label:'4.1 Assistive Tech Compat', principle: 'Robust',         level: 'A' },
];

const StatusBadge: React.FC<{ status: AccessibilityCheckStatus }> = ({ status }) => {
  const cfg = STATUS_CFG[status] || STATUS_CFG.NOT_CHECKED;
  return (
    <span style={{
      display: 'inline-flex', alignItems: 'center', gap: 4,
      background: cfg.bg, color: cfg.color,
      border: `1px solid ${cfg.color}40`,
      borderRadius: 999, padding: '2px 8px', fontSize: 11, fontWeight: 700,
    }}>
      {cfg.icon} {status.replace('_', ' ')}
    </span>
  );
};

type Tab = 'summary' | 'wcag' | 'formats' | 'support';

// ── Main Component ────────────────────────────────────────────────────────────
const Accessibility: React.FC = () => {
  const { user } = useAuth();
  const isAdmin = user?.roles.includes('ROLE_ADMIN') ?? false;
  const isInstructor = (user?.roles.includes('ROLE_INSTRUCTOR') || isAdmin) ?? false;

  const [tab, setTab] = useState<Tab>('summary');
  const [msg, setMsg] = useState<{ type: 'success' | 'danger'; text: string } | null>(null);
  const [loading, setLoading] = useState(true);

  // Data
  const [summary, setSummary] = useState<AccessibilitySummary | null>(null);
  const [checks, setChecks] = useState<WcagCheckResult[]>([]);
  const [formats, setFormats] = useState<AlternativeFormat[]>([]);

  // WCAG check form
  const [selectedCourseId, setSelectedCourseId] = useState('');
  const [checkForm, setCheckForm] = useState<RunWcagCheckRequest>({
    checkAltText: 'NOT_CHECKED', checkCaptions: 'NOT_CHECKED', checkTranscript: 'NOT_CHECKED',
    checkColourContrast: 'NOT_CHECKED', checkAdaptableContent: 'NOT_CHECKED',
    checkKeyboardAccess: 'NOT_CHECKED', checkPageTitles: 'NOT_CHECKED',
    checkLanguageDeclared: 'NOT_CHECKED', checkAssistiveTechCompat: 'NOT_CHECKED',
    auditorNotes: '',
  });
  const [savingCheck, setSavingCheck] = useState(false);
  const [expandedCheck, setExpandedCheck] = useState<number | null>(null);

  // Format form
  const [formatCourseId, setFormatCourseId] = useState('');
  const [formatForm, setFormatForm] = useState<AddAlternativeFormatRequest>({
    formatType: 'TRANSCRIPT', label: '', language: 'en', content: '', externalUrl: '', mimeType: '',
  });
  const [showFormatForm, setShowFormatForm] = useState(false);
  const [savingFormat, setSavingFormat] = useState(false);
  const [viewContent, setViewContent] = useState<AlternativeFormat | null>(null);

  // Support case form
  const [caseForm, setCaseForm] = useState<AccessibilityCaseRequest>({
    issueCategory: 'MISSING_CAPTIONS', title: '', description: '',
    assistiveTechnology: '', browser: '', courseId: undefined,
  });
  const [savingCase, setSavingCase] = useState(false);
  const [showCaseForm, setShowCaseForm] = useState(false);

  const flash = (type: 'success' | 'danger', text: string) => {
    setMsg({ type, text });
    setTimeout(() => setMsg(null), 6000);
  };

  const loadSummary = useCallback(async () => {
    if (!isInstructor) return;
    try {
      const res = await accessibilityApi.getSummary();
      if (res.success) setSummary(res.data);
    } catch { /* non-instructors skip */ }
  }, [isInstructor]);

  const loadChecks = useCallback(async () => {
    if (!isInstructor) return;
    try {
      const res = await accessibilityApi.getAllChecks();
      if (res.success) setChecks(res.data);
    } catch { }
  }, [isInstructor]);

  const loadFormats = useCallback(async () => {
    // All users can list formats if they know a courseId — load all here for admin view
    if (!isInstructor) return;
    // We show all formats in admin view — no specific course filtering here
  }, [isInstructor]);

  useEffect(() => {
    const init = async () => {
      setLoading(true);
      try {
        await Promise.all([loadSummary(), loadChecks()]);
      } finally { setLoading(false); }
    };
    init();
  }, []);

  useEffect(() => { if (tab === 'wcag') loadChecks(); }, [tab]);
  useEffect(() => { if (tab === 'summary') loadSummary(); }, [tab]);

  // ── WCAG check actions ─────────────────────────────────────────────────────
  const loadExistingCheck = async (courseId: string) => {
    if (!courseId) return;
    try {
      const res = await accessibilityApi.getCourseCheck(Number(courseId));
      if (res.success && res.data.lastCheckedAt) {
        const d = res.data;
        setCheckForm({
          checkAltText: d.checkAltText, checkCaptions: d.checkCaptions,
          checkTranscript: d.checkTranscript, checkColourContrast: d.checkColourContrast,
          checkAdaptableContent: d.checkAdaptableContent, checkKeyboardAccess: d.checkKeyboardAccess,
          checkPageTitles: d.checkPageTitles, checkLanguageDeclared: d.checkLanguageDeclared,
          checkAssistiveTechCompat: d.checkAssistiveTechCompat, auditorNotes: d.auditorNotes || '',
        });
      }
    } catch { }
  };

  const saveWcagCheck = async () => {
    if (!selectedCourseId) { flash('danger', 'Enter a course ID'); return; }
    setSavingCheck(true);
    try {
      const res = await accessibilityApi.runCheck(Number(selectedCourseId), checkForm);
      if (res.success) {
        setChecks(prev => {
          const exists = prev.findIndex(c => c.courseId === res.data.courseId);
          return exists >= 0 ? prev.map((c, i) => i === exists ? res.data : c) : [res.data, ...prev];
        });
        flash('success', `WCAG check saved — ${res.data.wcagAaCompliant ? '✅ AA Compliant' : '❌ Not AA Compliant'}`);
        loadSummary();
      }
    } catch (e: any) { flash('danger', e.response?.data?.error || 'Failed to save check'); }
    finally { setSavingCheck(false); }
  };

  // ── Format actions ─────────────────────────────────────────────────────────
  const loadCourseFormats = async (courseId: string) => {
    if (!courseId) return;
    try {
      const res = await accessibilityApi.getAllFormats(Number(courseId));
      if (res.success) setFormats(res.data);
    } catch { }
  };

  const saveFormat = async () => {
    if (!formatCourseId) { flash('danger', 'Enter a course ID'); return; }
    if (!formatForm.label) { flash('danger', 'Label is required'); return; }
    setSavingFormat(true);
    try {
      const res = await accessibilityApi.addFormat(Number(formatCourseId), formatForm);
      if (res.success) {
        setFormats(prev => [res.data, ...prev]);
        setShowFormatForm(false);
        setFormatForm({ formatType: 'TRANSCRIPT', label: '', language: 'en', content: '', externalUrl: '', mimeType: '' });
        flash('success', 'Alternative format added');
      }
    } catch (e: any) { flash('danger', e.response?.data?.error || 'Failed to add format'); }
    finally { setSavingFormat(false); }
  };

  const removeFormat = async (id: number) => {
    try {
      await accessibilityApi.deleteFormat(id);
      setFormats(prev => prev.filter(f => f.id !== id));
      flash('success', 'Format removed');
    } catch { flash('danger', 'Failed to remove format'); }
  };

  // ── Support case actions ───────────────────────────────────────────────────
  const submitCase = async () => {
    if (!caseForm.title || !caseForm.description) {
      flash('danger', 'Title and description are required'); return;
    }
    setSavingCase(true);
    try {
      const res = await accessibilityApi.createCase(caseForm);
      if (res.success) {
        setShowCaseForm(false);
        setCaseForm({ issueCategory: 'MISSING_CAPTIONS', title: '', description: '', assistiveTechnology: '', browser: '' });
        flash('success', `Accessibility case raised — case number will appear in your Support Cases`);
      }
    } catch (e: any) { flash('danger', e.response?.data?.error || 'Failed to submit case'); }
    finally { setSavingCase(false); }
  };

  if (loading) return <div className="loading-container"><div className="spinner"></div></div>;

  const tabs: { key: Tab; label: string }[] = [
    ...(isInstructor ? [
      { key: 'summary' as Tab, label: '🏠 Overview' },
      { key: 'wcag'    as Tab, label: '✅ WCAG Checks' },
      { key: 'formats' as Tab, label: '📄 Alternative Formats' },
    ] : []),
    { key: 'support', label: '♿ Report Accessibility Issue' },
  ];

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Accessibility &amp; Alternative Formats</h1>
          <p className="page-subtitle">US12 — WCAG 2.1 compliance checks, transcripts, captions, accessibility support</p>
        </div>
        {tab === 'support' && (
          <button className="btn btn-primary" onClick={() => setShowCaseForm(true)}>
            ♿ Report Issue
          </button>
        )}
        {tab === 'formats' && isInstructor && (
          <button className="btn btn-primary" onClick={() => setShowFormatForm(true)}>
            + Add Format
          </button>
        )}
      </div>

      {msg && (
        <div className={`alert alert-${msg.type}`} style={{ marginBottom: 16, position: 'relative' }}>
          {msg.text}
          <button onClick={() => setMsg(null)}
            style={{ position: 'absolute', right: 12, top: 8, background: 'none', border: 'none', cursor: 'pointer' }}>✕</button>
        </div>
      )}

      {/* Tabs */}
      <div style={{ display: 'flex', gap: 4, marginBottom: 24, borderBottom: '2px solid var(--border)', flexWrap: 'wrap' }}>
        {tabs.map(t => (
          <button key={t.key} onClick={() => setTab(t.key)} style={{
            padding: '8px 18px', background: 'none', border: 'none', cursor: 'pointer',
            fontWeight: tab === t.key ? 700 : 400,
            color: tab === t.key ? 'var(--primary)' : 'var(--text-muted)',
            borderBottom: tab === t.key ? '2px solid var(--primary)' : '2px solid transparent',
            marginBottom: -2, fontSize: 14,
          }}>{t.label}</button>
        ))}
      </div>

      {/* ══ TAB: Summary ══ */}
      {tab === 'summary' && isInstructor && summary && (
        <div>
          {/* KPI cards */}
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill,minmax(160px,1fr))', gap: 14, marginBottom: 24 }}>
            {[
              { label: 'Total Courses',      value: summary.totalCourses,           color: '#3b82f6', icon: '📚' },
              { label: 'Checked',            value: summary.checkedCourses,         color: '#7c3aed', icon: '🔍' },
              { label: 'WCAG AA Compliant',  value: summary.wcagAaCompliantCourses, color: '#16a34a', icon: '✅' },
              { label: 'Non-Compliant',      value: summary.nonCompliantCourses,    color: '#dc2626', icon: '❌' },
              { label: 'Not Checked',        value: summary.notCheckedCourses,      color: '#d97706', icon: '⬜' },
              { label: 'Open A11y Cases',    value: summary.openAccessibilityCases, color: '#ef4444', icon: '🎫' },
            ].map(s => (
              <div key={s.label} className="card" style={{ textAlign: 'center' }}>
                <div style={{ fontSize: 26, marginBottom: 4 }}>{s.icon}</div>
                <div style={{ fontSize: 26, fontWeight: 800, color: s.color }}>{s.value}</div>
                <div style={{ fontSize: 11, color: 'var(--text-muted)', marginTop: 2 }}>{s.label}</div>
              </div>
            ))}
          </div>

          {/* Compliance rate bar */}
          <div className="card" style={{ marginBottom: 20 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
              <h3 style={{ margin: 0, fontSize: 15 }}>Overall WCAG AA Compliance Rate</h3>
              <span style={{ fontSize: 22, fontWeight: 800, color: summary.overallComplianceRate >= 75 ? '#16a34a' : summary.overallComplianceRate >= 50 ? '#d97706' : '#dc2626' }}>
                {summary.overallComplianceRate.toFixed(1)}%
              </span>
            </div>
            <div style={{ height: 16, background: '#f1f5f9', borderRadius: 8, overflow: 'hidden' }}>
              <div style={{
                width: `${summary.overallComplianceRate}%`, height: '100%', borderRadius: 8,
                background: summary.overallComplianceRate >= 75 ? '#16a34a' : summary.overallComplianceRate >= 50 ? '#d97706' : '#dc2626',
                transition: 'width 0.5s',
              }} />
            </div>
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16, marginBottom: 20 }}>
            {/* Alternative format coverage */}
            <div className="card">
              <h3 style={{ margin: '0 0 14px', fontSize: 15 }}>📄 Alternative Format Coverage</h3>
              {Object.keys(summary.alternativeFormatCoverage || {}).length === 0 ? (
                <div style={{ color: 'var(--text-muted)', fontSize: 13 }}>No alternative formats added yet</div>
              ) : (
                Object.entries(summary.alternativeFormatCoverage).map(([type, count]) => (
                  <div key={type} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '8px 0', borderBottom: '1px solid var(--border)' }}>
                    <span style={{ fontSize: 13 }}>{FORMAT_LABELS[type as AlternativeFormatType] || type}</span>
                    <span style={{ fontWeight: 700, fontSize: 14, color: 'var(--primary)' }}>
                      {count} course{count !== 1 ? 's' : ''}
                    </span>
                  </div>
                ))
              )}
            </div>

            {/* Non-compliant courses */}
            <div className="card" style={{ border: summary.nonCompliantCoursesList.length > 0 ? '1px solid #fecaca' : undefined }}>
              <h3 style={{ margin: '0 0 14px', fontSize: 15, color: '#dc2626' }}>❌ Courses Needing Attention</h3>
              {summary.nonCompliantCoursesList.length === 0 ? (
                <div style={{ color: 'var(--text-muted)', fontSize: 13 }}>All checked courses are compliant 🎉</div>
              ) : (
                summary.nonCompliantCoursesList.slice(0, 6).map(c => (
                  <div key={c.courseId} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '6px 0', borderBottom: '1px solid var(--border)' }}>
                    <span style={{ fontSize: 13, fontWeight: 500 }}>{c.courseTitle}</span>
                    <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
                      <span style={{ fontSize: 11, color: '#dc2626' }}>{c.failCount} fail{c.failCount !== 1 ? 's' : ''}</span>
                      <span style={{ fontSize: 11, color: 'var(--text-muted)' }}>{c.compliancePercent.toFixed(0)}%</span>
                    </div>
                  </div>
                ))
              )}
            </div>
          </div>
        </div>
      )}

      {/* ══ TAB: WCAG Checks (US12 AC1) ══ */}
      {tab === 'wcag' && isInstructor && (
        <div>
          {/* WCAG Check Form */}
          <div className="card" style={{ marginBottom: 20 }}>
            <h3 style={{ margin: '0 0 16px', fontSize: 15 }}>🔍 Run WCAG 2.1 Check</h3>
            <div style={{ display: 'flex', gap: 10, marginBottom: 16, flexWrap: 'wrap' }}>
              <input className="form-control" type="number" style={{ width: 160 }}
                placeholder="Course ID"
                value={selectedCourseId}
                onChange={e => {
                  setSelectedCourseId(e.target.value);
                  if (e.target.value) loadExistingCheck(e.target.value);
                }} />
              <span style={{ fontSize: 12, color: 'var(--text-muted)', alignSelf: 'center' }}>
                Enter the Course ID to check, then set each criterion below
              </span>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill,minmax(320px,1fr))', gap: 10, marginBottom: 16 }}>
              {WCAG_CRITERIA.map(({ field, label, principle, level }) => (
                <div key={field} style={{
                  display: 'flex', alignItems: 'center', justifyContent: 'space-between',
                  padding: '10px 14px', background: 'var(--bg)', borderRadius: 8,
                  border: `1px solid ${STATUS_CFG[checkForm[field] as AccessibilityCheckStatus]?.color}40`,
                }}>
                  <div>
                    <div style={{ fontWeight: 600, fontSize: 13 }}>{label}</div>
                    <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>
                      {principle} · Level {level}
                    </div>
                  </div>
                  <select
                    className="form-control"
                    style={{ width: 130, fontSize: 12 }}
                    value={checkForm[field] as string}
                    onChange={e => setCheckForm(f => ({ ...f, [field]: e.target.value as AccessibilityCheckStatus }))}
                  >
                    <option value="NOT_CHECKED">⬜ Not Checked</option>
                    <option value="PASS">✅ Pass</option>
                    <option value="WARNING">⚠️ Warning</option>
                    <option value="FAIL">❌ Fail</option>
                  </select>
                </div>
              ))}
            </div>

            <div style={{ marginBottom: 14 }}>
              <label className="form-label">Auditor Notes</label>
              <textarea className="form-control" rows={3}
                placeholder="Document findings, remediation steps, or exceptions..."
                value={checkForm.auditorNotes}
                onChange={e => setCheckForm(f => ({ ...f, auditorNotes: e.target.value }))} />
            </div>

            <button className="btn btn-primary" onClick={saveWcagCheck} disabled={savingCheck}>
              {savingCheck ? '⏳ Saving...' : '💾 Save WCAG Check'}
            </button>
          </div>

          {/* Results table */}
          {checks.length === 0 ? (
            <div className="card"><div className="empty-state">
              <div className="empty-icon">✅</div>
              <div className="empty-title">No checks recorded yet</div>
              <div className="empty-desc">Use the form above to record WCAG check results for each course</div>
            </div></div>
          ) : (
            <div className="card" style={{ padding: 0 }}>
              <div className="table-wrapper">
                <table>
                  <thead>
                    <tr>
                      <th>Course</th>
                      <th>AA?</th>
                      <th>Pass</th>
                      <th>Fail</th>
                      <th>Warn</th>
                      <th>Score</th>
                      <th>Last Checked</th>
                      <th>By</th>
                      <th></th>
                    </tr>
                  </thead>
                  <tbody>
                    {checks.map(c => (
                      <React.Fragment key={c.courseId}>
                        <tr>
                          <td><strong>{c.courseTitle}</strong></td>
                          <td>
                            <span style={{ fontWeight: 800, color: c.wcagAaCompliant ? '#16a34a' : '#dc2626' }}>
                              {c.wcagAaCompliant ? '✅ Yes' : '❌ No'}
                            </span>
                          </td>
                          <td><span style={{ color: '#16a34a', fontWeight: 700 }}>{c.passCount}</span></td>
                          <td><span style={{ color: '#dc2626', fontWeight: 700 }}>{c.failCount}</span></td>
                          <td><span style={{ color: '#d97706', fontWeight: 700 }}>{c.warningCount}</span></td>
                          <td>
                            <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                              <div style={{ width: 60, height: 6, background: '#f1f5f9', borderRadius: 3, overflow: 'hidden' }}>
                                <div style={{ width: `${c.compliancePercent}%`, height: '100%', background: c.compliancePercent >= 75 ? '#16a34a' : '#d97706', borderRadius: 3 }} />
                              </div>
                              <span style={{ fontSize: 11, fontWeight: 600 }}>{c.compliancePercent.toFixed(0)}%</span>
                            </div>
                          </td>
                          <td style={{ fontSize: 12 }}>{fmtDate(c.lastCheckedAt)}</td>
                          <td style={{ fontSize: 12, color: 'var(--text-muted)' }}>{c.checkedBy || '—'}</td>
                          <td>
                            <button className="btn btn-secondary btn-sm"
                              onClick={() => setExpandedCheck(expandedCheck === c.courseId ? null : c.courseId)}>
                              {expandedCheck === c.courseId ? 'Close' : 'Detail'}
                            </button>
                          </td>
                        </tr>
                        {expandedCheck === c.courseId && (
                          <tr>
                            <td colSpan={9} style={{ background: '#f8fafc', padding: '16px 20px' }}>
                              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill,minmax(240px,1fr))', gap: 8, marginBottom: 12 }}>
                                {WCAG_CRITERIA.map(({ field, label }) => (
                                  <div key={field} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                                    <span style={{ fontSize: 12 }}>{label}</span>
                                    <StatusBadge status={(c as any)[field] || 'NOT_CHECKED'} />
                                  </div>
                                ))}
                              </div>
                              {c.auditorNotes && (
                                <div style={{ background: '#fff', borderRadius: 8, padding: '10px 14px', fontSize: 13, border: '1px solid var(--border)' }}>
                                  <strong>Notes:</strong> {c.auditorNotes}
                                </div>
                              )}
                            </td>
                          </tr>
                        )}
                      </React.Fragment>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </div>
      )}

      {/* ══ TAB: Alternative Formats (US12 AC2) ══ */}
      {tab === 'formats' && isInstructor && (
        <div>
          {/* Course picker */}
          <div className="card" style={{ marginBottom: 20 }}>
            <h3 style={{ margin: '0 0 12px', fontSize: 15 }}>📂 View Formats for a Course</h3>
            <div style={{ display: 'flex', gap: 10 }}>
              <input className="form-control" type="number" style={{ width: 160 }}
                placeholder="Course ID"
                value={formatCourseId}
                onChange={e => { setFormatCourseId(e.target.value); if (e.target.value) loadCourseFormats(e.target.value); }} />
              <span style={{ alignSelf: 'center', fontSize: 13, color: 'var(--text-muted)' }}>
                {formats.length > 0 ? `${formats.length} format${formats.length !== 1 ? 's' : ''} found` : 'Enter a course ID to view its formats'}
              </span>
            </div>
          </div>

          {/* Add format form */}
          {showFormatForm && (
            <div className="card" style={{ marginBottom: 20 }}>
              <h3 style={{ margin: '0 0 14px', fontSize: 15 }}>+ Add Alternative Format</h3>
              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 14 }}>
                <div>
                  <label className="form-label">Course ID *</label>
                  <input className="form-control" type="number" value={formatCourseId}
                    onChange={e => setFormatCourseId(e.target.value)} />
                </div>
                <div>
                  <label className="form-label">Format Type *</label>
                  <select className="form-control" value={formatForm.formatType}
                    onChange={e => setFormatForm(f => ({ ...f, formatType: e.target.value as AlternativeFormatType }))}>
                    {Object.entries(FORMAT_LABELS).map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                  </select>
                </div>
                <div>
                  <label className="form-label">Label *</label>
                  <input className="form-control" placeholder="e.g. Module 1 Transcript — English"
                    value={formatForm.label} onChange={e => setFormatForm(f => ({ ...f, label: e.target.value }))} />
                </div>
                <div>
                  <label className="form-label">Language</label>
                  <input className="form-control" placeholder="en" value={formatForm.language}
                    onChange={e => setFormatForm(f => ({ ...f, language: e.target.value }))} />
                </div>
              </div>
              <div style={{ marginTop: 14 }}>
                <label className="form-label">
                  {formatForm.formatType === 'TRANSCRIPT' || formatForm.formatType === 'CLOSED_CAPTIONS' || formatForm.formatType === 'EASY_READ' || formatForm.formatType === 'BRAILLE_READY'
                    ? 'Content (paste text / SRT / VTT here)'
                    : 'External URL (video or hosted file)'}
                </label>
                {(formatForm.formatType === 'AUDIO_DESCRIPTION' || formatForm.formatType === 'SIGN_LANGUAGE') ? (
                  <input className="form-control" placeholder="https://..."
                    value={formatForm.externalUrl} onChange={e => setFormatForm(f => ({ ...f, externalUrl: e.target.value }))} />
                ) : (
                  <textarea className="form-control" rows={8}
                    placeholder={formatForm.formatType === 'CLOSED_CAPTIONS'
                      ? '1\n00:00:01,000 --> 00:00:04,000\nWelcome to this course module.\n\n2\n00:00:05,000 --> 00:00:08,000\nToday we will cover...'
                      : 'Paste transcript text or caption file content here...'}
                    value={formatForm.content}
                    onChange={e => setFormatForm(f => ({ ...f, content: e.target.value }))} />
                )}
              </div>
              <div style={{ display: 'flex', gap: 10, marginTop: 14 }}>
                <button className="btn btn-secondary" onClick={() => setShowFormatForm(false)}>Cancel</button>
                <button className="btn btn-primary" onClick={saveFormat} disabled={savingFormat}>
                  {savingFormat ? 'Adding...' : '✅ Add Format'}
                </button>
              </div>
            </div>
          )}

          {/* Formats list */}
          {formats.length === 0 ? (
            <div className="card"><div className="empty-state">
              <div className="empty-icon">📄</div>
              <div className="empty-title">No alternative formats</div>
              <div className="empty-desc">Enter a course ID above to view its formats, or click "+ Add Format"</div>
            </div></div>
          ) : (
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill,minmax(340px,1fr))', gap: 14 }}>
              {formats.map(fmt => (
                <div key={fmt.id} className="card" style={{ opacity: fmt.active ? 1 : 0.55 }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: 10 }}>
                    <div>
                      <div style={{ fontWeight: 700, fontSize: 14 }}>{fmt.label}</div>
                      <div style={{ fontSize: 12, color: 'var(--text-muted)', marginTop: 2 }}>
                        {FORMAT_LABELS[fmt.formatType]} · {fmt.language.toUpperCase()}
                      </div>
                    </div>
                    {!fmt.active && <span style={{ fontSize: 10, color: '#6b7280', border: '1px solid #e5e7eb', borderRadius: 4, padding: '1px 6px' }}>Inactive</span>}
                  </div>
                  <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginBottom: 10 }}>
                    {fmt.fileSizeBytes && (
                      <span style={{ fontSize: 11, color: 'var(--text-muted)' }}>
                        {(fmt.fileSizeBytes / 1024).toFixed(1)} KB
                      </span>
                    )}
                    {fmt.mimeType && <span style={{ fontSize: 11, color: 'var(--text-muted)' }}>{fmt.mimeType}</span>}
                    <span style={{ fontSize: 11, color: 'var(--text-muted)' }}>Added {fmtDate(fmt.createdAt)}</span>
                  </div>
                  {fmt.externalUrl && (
                    <a href={fmt.externalUrl} target="_blank" rel="noopener noreferrer"
                      className="btn btn-secondary btn-sm" style={{ marginBottom: 8, display: 'inline-block' }}>
                      🔗 Open Link
                    </a>
                  )}
                  <div style={{ display: 'flex', gap: 8 }}>
                    {fmt.content && (
                      <button className="btn btn-secondary btn-sm" onClick={() => setViewContent(fmt)}>
                        👁 View Content
                      </button>
                    )}
                    {isInstructor && fmt.active && (
                      <button className="btn btn-danger btn-sm" onClick={() => removeFormat(fmt.id)}>Remove</button>
                    )}
                  </div>
                </div>
              ))}
            </div>
          )}

          {/* Content viewer modal */}
          {viewContent && (
            <div className="modal-overlay" onClick={() => setViewContent(null)}>
              <div className="modal" onClick={e => e.stopPropagation()} style={{ maxWidth: 700, width: '95%' }}>
                <div className="modal-header">
                  <h2 className="modal-title">{viewContent.label}</h2>
                  <button className="modal-close" onClick={() => setViewContent(null)}>✕</button>
                </div>
                <pre style={{
                  background: 'var(--bg)', borderRadius: 8, padding: 16,
                  fontSize: 13, maxHeight: 400, overflow: 'auto', whiteSpace: 'pre-wrap',
                  fontFamily: viewContent.formatType === 'CLOSED_CAPTIONS' ? 'monospace' : 'inherit',
                }}>
                  {viewContent.content}
                </pre>
                <div style={{ marginTop: 12, display: 'flex', justifyContent: 'flex-end' }}>
                  <button className="btn btn-primary" onClick={() => {
                    const blob = new Blob([viewContent.content!], { type: 'text/plain' });
                    const url = URL.createObjectURL(blob);
                    const a = document.createElement('a');
                    a.href = url;
                    a.download = `${viewContent.label}.${viewContent.formatType === 'CLOSED_CAPTIONS' ? 'srt' : 'txt'}`;
                    a.click();
                    URL.revokeObjectURL(url);
                  }}>⬇ Download</button>
                </div>
              </div>
            </div>
          )}
        </div>
      )}

      {/* ══ TAB: Report Accessibility Issue (US12 AC3) ══ */}
      {tab === 'support' && (
        <div>
          {/* Info banner */}
          <div className="card" style={{ marginBottom: 16, background: '#eff6ff', border: '1px solid #bfdbfe' }}>
            <h3 style={{ margin: '0 0 8px', color: '#1d4ed8' }}>♿ Accessibility Support</h3>
            <p style={{ margin: 0, fontSize: 14, color: '#374151', lineHeight: 1.7 }}>
              If you encounter an accessibility barrier — missing captions, screen reader issues, colour contrast problems,
              or any other WCAG-related issue — report it here. Your case will be routed to our Accessibility team
              with a <strong>48-hour SLA</strong>.
            </p>
          </div>

          {/* Accessibility issue form */}
          {showCaseForm ? (
            <div className="card">
              <h3 style={{ margin: '0 0 16px', fontSize: 15 }}>Report an Accessibility Issue</h3>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
                <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 14 }}>
                  <div>
                    <label className="form-label">Issue Category *</label>
                    <select className="form-control" value={caseForm.issueCategory}
                      onChange={e => setCaseForm(f => ({ ...f, issueCategory: e.target.value }))}>
                      {ISSUE_CATEGORIES.map(c => <option key={c.value} value={c.value}>{c.label}</option>)}
                    </select>
                  </div>
                  <div>
                    <label className="form-label">Course ID (optional)</label>
                    <input className="form-control" type="number" placeholder="Leave blank if platform-wide"
                      value={caseForm.courseId || ''}
                      onChange={e => setCaseForm(f => ({ ...f, courseId: e.target.value ? Number(e.target.value) : undefined }))} />
                  </div>
                  <div>
                    <label className="form-label">Assistive Technology</label>
                    <input className="form-control" placeholder="e.g. JAWS, NVDA, VoiceOver, Dragon"
                      value={caseForm.assistiveTechnology}
                      onChange={e => setCaseForm(f => ({ ...f, assistiveTechnology: e.target.value }))} />
                  </div>
                  <div>
                    <label className="form-label">Browser</label>
                    <input className="form-control" placeholder="e.g. Chrome 120, Firefox 121"
                      value={caseForm.browser}
                      onChange={e => setCaseForm(f => ({ ...f, browser: e.target.value }))} />
                  </div>
                </div>
                <div>
                  <label className="form-label">Issue Title *</label>
                  <input className="form-control" placeholder="Brief description of the accessibility issue"
                    value={caseForm.title}
                    onChange={e => setCaseForm(f => ({ ...f, title: e.target.value }))} />
                </div>
                <div>
                  <label className="form-label">Detailed Description *</label>
                  <textarea className="form-control" rows={5}
                    placeholder="Describe the issue in detail — what you were trying to do, what happened, and what you expected to happen..."
                    value={caseForm.description}
                    onChange={e => setCaseForm(f => ({ ...f, description: e.target.value }))} />
                </div>
              </div>
              <div style={{ display: 'flex', gap: 10, marginTop: 16 }}>
                <button className="btn btn-secondary" onClick={() => setShowCaseForm(false)}>Cancel</button>
                <button className="btn btn-primary" onClick={submitCase} disabled={savingCase}>
                  {savingCase ? '⏳ Submitting...' : '♿ Submit Issue'}
                </button>
              </div>
            </div>
          ) : (
            <div>
              {/* Issue categories info */}
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill,minmax(260px,1fr))', gap: 14 }}>
                {ISSUE_CATEGORIES.map(cat => (
                  <div key={cat.value} className="card" style={{ cursor: 'pointer' }}
                    onClick={() => { setCaseForm(f => ({ ...f, issueCategory: cat.value })); setShowCaseForm(true); }}>
                    <div style={{ fontSize: 22, marginBottom: 8 }}>{cat.label.split(' ')[0]}</div>
                    <div style={{ fontWeight: 600, fontSize: 14 }}>{cat.label.slice(2)}</div>
                    <div style={{ fontSize: 12, color: 'var(--text-muted)', marginTop: 4 }}>
                      Click to report this type of issue
                    </div>
                  </div>
                ))}
              </div>

              <div className="card" style={{ marginTop: 20, background: '#f0fdf4', border: '1px solid #bbf7d0' }}>
                <h4 style={{ margin: '0 0 8px', color: '#16a34a' }}>📋 What happens after you report</h4>
                <ul style={{ margin: 0, paddingLeft: 20, fontSize: 13, color: '#374151', lineHeight: 2 }}>
                  <li>Your case is immediately routed to the Accessibility Support queue</li>
                  <li>Priority is set to <strong>HIGH</strong> automatically</li>
                  <li>SLA: we aim to respond within <strong>48 hours</strong></li>
                  <li>Track your case status in <strong>Support Cases</strong></li>
                  <li>Verified issues trigger WCAG check updates for the affected course</li>
                </ul>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default Accessibility;
