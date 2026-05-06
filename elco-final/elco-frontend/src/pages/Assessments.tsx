import React, { useEffect, useState, useCallback, useRef } from 'react';
import { assessmentApi } from '../api/assessmentApi';
import { useAuth } from '../context/AuthContext';
import {
  Quiz, CreateQuizRequest, Question, CreateQuestionRequest,
  QuizAttempt, AnswerSubmission, DeliveredQuestion,
  ProctoringIncident, IncidentType, AttemptStatus, AssessmentSummary,
} from '../types';

// ── Helpers ───────────────────────────────────────────────────────────────────
const fmtDT = (s?: string) => s
  ? new Date(s).toLocaleString('en-US', { month: 'short', day: 'numeric', year: 'numeric', hour: '2-digit', minute: '2-digit' })
  : '—';

const STATUS_CFG: Record<AttemptStatus, { color: string; bg: string; label: string }> = {
  NOT_STARTED:  { color: '#6b7280', bg: '#f9fafb', label: 'Not Started' },
  IN_PROGRESS:  { color: '#d97706', bg: '#fffbeb', label: 'In Progress' },
  SUBMITTED:    { color: '#2563eb', bg: '#eff6ff', label: 'Submitted' },
  GRADED:       { color: '#16a34a', bg: '#f0fdf4', label: 'Graded' },
  FLAGGED:      { color: '#dc2626', bg: '#fef2f2', label: '🚩 Flagged' },
  INVALIDATED:  { color: '#374151', bg: '#f3f4f6', label: 'Invalidated' },
};

const INCIDENT_LABELS: Record<IncidentType, string> = {
  IDENTITY_MISMATCH:    '🪪 Identity Mismatch',
  SUSPICIOUS_BEHAVIOUR: '👁️ Suspicious Behaviour',
  TIME_EXCEEDED:        '⏱️ Time Exceeded',
  COPY_PASTE_DETECTED:  '📋 Copy-Paste Detected',
  MULTIPLE_SUBMISSIONS: '🔁 Multiple Submissions',
  ADMIN_REVIEW:         '👮 Admin Review',
};

const StatusBadge: React.FC<{ status: AttemptStatus }> = ({ status }) => {
  const cfg = STATUS_CFG[status] || STATUS_CFG.NOT_STARTED;
  return (
    <span style={{
      background: cfg.bg, color: cfg.color,
      border: `1px solid ${cfg.color}40`,
      borderRadius: 999, padding: '2px 10px', fontSize: 11, fontWeight: 700,
    }}>{cfg.label}</span>
  );
};

const ScoreBar: React.FC<{ pct: number; pass: number }> = ({ pct, pass }) => (
  <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
    <div style={{ flex: 1, height: 8, background: '#f1f5f9', borderRadius: 4, overflow: 'hidden', position: 'relative' }}>
      <div style={{ width: `${Math.min(100, pct)}%`, height: '100%', background: pct >= pass ? '#16a34a' : '#dc2626', borderRadius: 4 }} />
      <div style={{ position: 'absolute', left: `${pass}%`, top: 0, height: '100%', width: 2, background: '#374151' }} />
    </div>
    <span style={{ fontSize: 12, fontWeight: 700, color: pct >= pass ? '#16a34a' : '#dc2626', minWidth: 40 }}>
      {pct.toFixed(1)}%
    </span>
  </div>
);

type Tab = 'overview' | 'manage' | 'take' | 'results' | 'incidents';

// ── Feature info card — shown on overview tab ──────────────────────────────
const FeatureInfoCard: React.FC = () => (
  <div className="card" style={{ background: '#eff6ff', border: '1px solid #bfdbfe' }}>
    <h3 style={{ margin: '0 0 10px', color: '#1d4ed8' }}>🔐 US06 Integrity Features Active</h3>
    <ul style={{ margin: 0, paddingLeft: 20, lineHeight: 2, fontSize: 13, color: '#374151' }}>
      <li><strong>AC1:</strong> Randomised question banks — each attempt draws N random questions from the pool</li>
      <li><strong>AC1:</strong> Configurable time limits with auto-submit on expiry</li>
      <li><strong>AC2:</strong> Identity confirmation — name check before proctored attempts</li>
      <li><strong>AC2:</strong> Incident flagging — copy/paste, time exceeded, identity mismatch auto-detected</li>
      <li><strong>AC3:</strong> SHA-256 result hash — computed at submission, verified on every read</li>
      <li><strong>AC3:</strong> Tamper-evident audit trail — all invalidations logged with reason + actor</li>
    </ul>
  </div>
);

// ── Main Component ─────────────────────────────────────────────────────────────
const Assessments: React.FC = () => {
  const { user } = useAuth();
  const isAdmin = user?.roles.includes('ROLE_ADMIN') ?? false;
  const isInstructor = (user?.roles.includes('ROLE_INSTRUCTOR') || isAdmin) ?? false;

  const [tab, setTab] = useState<Tab>(isInstructor ? 'overview' : 'take');
  const [msg, setMsg] = useState<{ type: 'success' | 'danger'; text: string } | null>(null);
  const [loading, setLoading] = useState(true);

  // Overview
  const [summary, setSummary] = useState<AssessmentSummary | null>(null);
  const [summaryLoading, setSummaryLoading] = useState(false);
  const [summaryError, setSummaryError] = useState('');

  // Manage tab
  const [quizCourseId, setQuizCourseId] = useState('');
  const [quizzes, setQuizzes] = useState<Quiz[]>([]);
  const [selectedQuiz, setSelectedQuiz] = useState<Quiz | null>(null);
  const [questions, setQuestions] = useState<Question[]>([]);
  const [showQuizForm, setShowQuizForm] = useState(false);
  const [editingQuiz, setEditingQuiz] = useState<Quiz | null>(null);
  const [quizForm, setQuizForm] = useState<CreateQuizRequest>({
    courseId: 0, title: '', description: '', timeLimitMinutes: 30,
    questionsPerAttempt: 10, passScorePercent: 70, maxAttempts: 1,
    randomiseOptions: true, grantsCertification: false, proctoringEnabled: false,
  });
  const [showQuestionForm, setShowQuestionForm] = useState(false);
  const [questionForm, setQuestionForm] = useState<CreateQuestionRequest>({
    questionType: 'MULTIPLE_CHOICE', stem: '', bankTag: '', points: 1, explanation: '',
    options: [
      { optionText: '', correct: true, displayOrder: 1 },
      { optionText: '', correct: false, displayOrder: 2 },
      { optionText: '', correct: false, displayOrder: 3 },
      { optionText: '', correct: false, displayOrder: 4 },
    ],
  });

  // Take quiz tab (learner)
  const [myAttempts, setMyAttempts] = useState<QuizAttempt[]>([]);
  const [activeAttempt, setActiveAttempt] = useState<QuizAttempt | null>(null);
  const [answers, setAnswers] = useState<Record<number, AnswerSubmission>>({});
  const [takeQuizId, setTakeQuizId] = useState('');
  const [identityName, setIdentityName] = useState('');
  const [identityDeclaration, setIdentityDeclaration] = useState(false);
  const [showIdentityForm, setShowIdentityForm] = useState(false);
  const [pendingProctoredQuizId, setPendingProctoredQuizId] = useState<number | null>(null);
  const [timeLeft, setTimeLeft] = useState<number | null>(null);
  const timerRef = useRef<ReturnType<typeof setInterval> | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [resultAttempt, setResultAttempt] = useState<QuizAttempt | null>(null);

  // Results tab
  const [resultQuizId, setResultQuizId] = useState('');
  const [attempts, setAttempts] = useState<QuizAttempt[]>([]);
  const [selectedAttempt, setSelectedAttempt] = useState<QuizAttempt | null>(null);

  // Incidents tab
  const [incidents, setIncidents] = useState<ProctoringIncident[]>([]);
  const [resolvingId, setResolvingId] = useState<number | null>(null);
  const [resolveNotes, setResolveNotes] = useState('');

  const flash = (type: 'success' | 'danger', text: string) => {
    setMsg({ type, text });
    setTimeout(() => setMsg(null), 6000);
  };

  const loadSummary = useCallback(async () => {
    if (!isInstructor) return;
    setSummaryLoading(true);
    setSummaryError('');
    try {
      const r = await assessmentApi.getSummary();
      if (r.success) setSummary(r.data);
      else setSummaryError(r.error || 'Failed to load summary');
    } catch (e: any) {
      const msg = e.response?.data?.error || e.response?.data?.message || e.message || 'Failed to load summary';
      setSummaryError(msg);
    } finally {
      setSummaryLoading(false);
    }
  }, [isInstructor]);

  const loadMyAttempts = useCallback(async () => {
    try {
      const r = await assessmentApi.getMyAttempts();
      if (r.success) setMyAttempts(r.data.content);
    } catch (e: any) {
      // non-fatal — learners just see an empty list on first load
      console.warn('Could not load my attempts:', e?.message);
    }
  }, []);

  const loadIncidents = useCallback(async () => {
    if (!isInstructor) return;
    try { const r = await assessmentApi.getOpenIncidents(); if (r.success) setIncidents(r.data.content); } catch { }
  }, [isInstructor]);

  useEffect(() => {
    const init = async () => {
      setLoading(true);
      try { await Promise.all([isInstructor ? loadSummary() : Promise.resolve(), loadMyAttempts()]); }
      finally { setLoading(false); }
    };
    init();
  }, []);

  useEffect(() => { if (tab === 'incidents' && isInstructor) loadIncidents(); }, [tab]);
  useEffect(() => { if (tab === 'overview' && isInstructor) loadSummary(); }, [tab]);

  // Timer
  useEffect(() => {
    if (activeAttempt?.deadlineAt) {
      const update = () => {
        const left = Math.max(0, Math.floor((new Date(activeAttempt.deadlineAt!).getTime() - Date.now()) / 1000));
        setTimeLeft(left);
        if (left === 0) { clearInterval(timerRef.current!); handleAutoSubmit(); }
      };
      update();
      timerRef.current = setInterval(update, 1000);
      return () => clearInterval(timerRef.current!);
    }
  }, [activeAttempt]);

  const fmtTime = (s: number) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;

  // ── Manage: Quiz CRUD ──────────────────────────────────────────────────────
  const loadQuizzes = async (courseId: string) => {
    if (!courseId) return;
    try {
      const r = await assessmentApi.getQuizzesByCourse(Number(courseId));
      if (r.success) setQuizzes(r.data);
    } catch { flash('danger', 'Failed to load quizzes'); }
  };

  const loadQuestions = async (quizId: number) => {
    try { const r = await assessmentApi.getQuestions(quizId); if (r.success) setQuestions(r.data); } catch { }
  };

  const saveQuiz = async () => {
    // Validate required fields before hitting the API
    if (!quizForm.title.trim()) { flash('danger', 'Quiz title is required'); return; }
    const cid = Number(quizCourseId);
    if (!cid || cid <= 0) { flash('danger', 'Please enter a valid Course ID before saving'); return; }
    if (quizForm.questionsPerAttempt < 1) { flash('danger', 'Questions per attempt must be at least 1'); return; }
    try {
      const req = { ...quizForm, courseId: cid };
      const r = editingQuiz
        ? await assessmentApi.updateQuiz(editingQuiz.id, req)
        : await assessmentApi.createQuiz(req);
      if (r.success) {
        setQuizzes(prev => editingQuiz ? prev.map(q => q.id === r.data.id ? r.data : q) : [r.data, ...prev]);
        setShowQuizForm(false); setEditingQuiz(null);
        flash('success', editingQuiz ? 'Quiz updated' : 'Quiz created');
        // Reload quizzes list for this course
        if (quizCourseId) loadQuizzes(quizCourseId);
      }
    } catch (e: any) {
      const errMsg = e.response?.data?.error || e.response?.data?.message || 'Failed to save quiz';
      flash('danger', errMsg);
    }
  };

  const saveQuestion = async () => {
    if (!selectedQuiz) return;
    try {
      const r = await assessmentApi.addQuestion(selectedQuiz.id, questionForm);
      if (r.success) {
        setQuestions(prev => [...prev, r.data]);
        setShowQuestionForm(false);
        setQuestionForm({ questionType: 'MULTIPLE_CHOICE', stem: '', bankTag: '', points: 1, explanation: '',
          options: [{ optionText: '', correct: true, displayOrder: 1 }, { optionText: '', correct: false, displayOrder: 2 },
                    { optionText: '', correct: false, displayOrder: 3 }, { optionText: '', correct: false, displayOrder: 4 }] });
        flash('success', 'Question added to bank');
      }
    } catch (e: any) { flash('danger', 'Failed to add question'); }
  };

  const removeQuestion = async (id: number) => {
    try {
      await assessmentApi.deleteQuestion(id);
      setQuestions(prev => prev.filter(q => q.id !== id));
      flash('success', 'Question removed');
    } catch { flash('danger', 'Failed'); }
  };

  // ── Take quiz ──────────────────────────────────────────────────────────────
  const startQuiz = async (quizId: number) => {
    try {
      // Check if quiz is proctored first
      const qr = await assessmentApi.getQuiz(quizId);
      if (qr.success && qr.data.proctoringEnabled) {
        setPendingProctoredQuizId(quizId);
        setShowIdentityForm(true);
        return;
      }
      const r = await assessmentApi.startAttempt(quizId);
      if (r.success) { setActiveAttempt(r.data); setAnswers({}); }
    } catch (e: any) { flash('danger', e.response?.data?.error || 'Cannot start quiz'); }
  };

  const startProctoredQuiz = async () => {
    if (!pendingProctoredQuizId || !identityName) return;
    try {
      const r = await assessmentApi.startProctoredAttempt(pendingProctoredQuizId, {
        fullName: identityName, declaration: identityDeclaration ? 'confirmed' : '',
      });
      if (r.success) {
        setActiveAttempt(r.data); setAnswers({});
        setShowIdentityForm(false); setIdentityName(''); setIdentityDeclaration(false);
        if (r.data.hasIncident) flash('danger', '⚠️ Identity mismatch detected — your attempt has been flagged');
      }
    } catch (e: any) { flash('danger', e.response?.data?.error || 'Failed'); }
  };

  const handleAnswer = (questionId: number, optionId: number, type: string) => {
    setAnswers(prev => {
      const existing = prev[questionId]?.selectedOptionIds || '';
      if (type === 'MULTIPLE_CHOICE' || type === 'TRUE_FALSE') {
        return { ...prev, [questionId]: { questionId, selectedOptionIds: String(optionId) } };
      } else { // MULTI_SELECT
        const ids = existing ? existing.split(',').map(Number) : [];
        const updated = ids.includes(optionId) ? ids.filter(id => id !== optionId) : [...ids, optionId];
        return { ...prev, [questionId]: { questionId, selectedOptionIds: updated.join(',') } };
      }
    });
  };

  const handleSubmit = async () => {
    if (!activeAttempt) return;
    setSubmitting(true);
    try {
      const r = await assessmentApi.submitAttempt(activeAttempt.id, {
        answers: Object.values(answers),
      });
      if (r.success) {
        setResultAttempt(r.data);
        setActiveAttempt(null);
        setAnswers({});
        if (timerRef.current) clearInterval(timerRef.current);
        await loadMyAttempts();
      }
    } catch (e: any) { flash('danger', e.response?.data?.error || 'Submit failed'); }
    finally { setSubmitting(false); }
  };

  const handleAutoSubmit = async () => {
    flash('danger', 'Time is up! Your attempt is being submitted automatically.');
    await handleSubmit();
  };

  // ── Client-side proctoring events ─────────────────────────────────────────
  useEffect(() => {
    if (!activeAttempt?.id) return;
    const onCopy = () => assessmentApi.flagIncident({
      attemptId: activeAttempt.id, incidentType: 'COPY_PASTE_DETECTED',
      description: 'Copy/paste clipboard event detected during attempt', severity: 'MEDIUM',
    }).catch(() => { });
    document.addEventListener('copy', onCopy);
    document.addEventListener('cut', onCopy);
    return () => { document.removeEventListener('copy', onCopy); document.removeEventListener('cut', onCopy); };
  }, [activeAttempt]);

  // ── Results ────────────────────────────────────────────────────────────────
  const loadAttemptsByQuiz = async (quizId: string) => {
    if (!quizId) return;
    try { const r = await assessmentApi.getAttemptsByQuiz(Number(quizId)); if (r.success) setAttempts(r.data.content); } catch { }
  };

  const verifyHash = async (attemptId: number) => {
    try {
      const r = await assessmentApi.verifyIntegrity(attemptId);
      flash(r.data ? 'success' : 'danger', r.message || (r.data ? '✅ Hash verified' : '⚠️ Tamper detected!'));
    } catch { flash('danger', 'Verification failed'); }
  };

  const invalidateAttempt = async (attemptId: number) => {
    const reason = window.prompt('Reason for invalidation:');
    if (!reason) return;
    try {
      const r = await assessmentApi.invalidateAttempt(attemptId, { reason });
      if (r.success) {
        setAttempts(prev => prev.map(a => a.id === attemptId ? r.data : a));
        flash('success', 'Result invalidated and logged to audit trail');
      }
    } catch (e: any) { flash('danger', e.response?.data?.error || 'Failed'); }
  };

  // ── Incidents ──────────────────────────────────────────────────────────────
  const resolveIncident = async (id: number) => {
    if (!resolveNotes.trim()) { flash('danger', 'Enter resolution notes'); return; }
    try {
      const r = await assessmentApi.resolveIncident(id, { resolutionNotes: resolveNotes });
      if (r.success) {
        setIncidents(prev => prev.filter(i => i.id !== id));
        setResolvingId(null); setResolveNotes('');
        flash('success', 'Incident resolved');
      }
    } catch { flash('danger', 'Failed'); }
  };

  if (loading) return <div className="loading-container"><div className="spinner"></div></div>;

  const tabs: { key: Tab; label: string }[] = [
    ...(isInstructor ? [
      { key: 'overview' as Tab, label: '📊 Overview' },
      { key: 'manage'   as Tab, label: '⚙️ Quiz Builder' },
      { key: 'results'  as Tab, label: '📋 Results' },
      { key: 'incidents'as Tab, label: `🚩 Incidents${incidents.length > 0 ? ` (${incidents.length})` : ''}` },
    ] : []),
    { key: 'take', label: '📝 Take Quiz' },
  ];

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Assessments</h1>
          <p className="page-subtitle">US06 — Proctoring, randomised question banks, tamper-evident results</p>
        </div>
        {tab === 'manage' && isInstructor && (
          <button className="btn btn-primary" onClick={() => { setEditingQuiz(null); setShowQuizForm(true); }}>
            + New Quiz
          </button>
        )}
      </div>

      {msg && (
        <div className={`alert alert-${msg.type}`} style={{ marginBottom: 16, position: 'relative' }}>
          {msg.text}
          <button onClick={() => setMsg(null)} style={{ position: 'absolute', right: 12, top: 8, background: 'none', border: 'none', cursor: 'pointer' }}>✕</button>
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

      {/* ══ TAB: Overview ══ */}
      {tab === 'overview' && isInstructor && (
        <div>
          {summaryLoading ? (
            <div className="loading-container"><div className="spinner"></div></div>
          ) : summaryError ? (
            <div>
              <div className="alert alert-danger" style={{ marginBottom: 16 }}>
                Could not load statistics: {summaryError}
                <button className="btn btn-secondary btn-sm" style={{ marginLeft: 12 }} onClick={loadSummary}>
                  Retry
                </button>
              </div>
              <FeatureInfoCard />
            </div>
          ) : (
            <div>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill,minmax(160px,1fr))', gap: 14, marginBottom: 24 }}>
                {[
                  { label: 'Total Quizzes',  value: summary?.totalQuizzes ?? 0,        color: '#3b82f6', icon: '📝' },
                  { label: 'Total Attempts', value: summary?.totalAttempts ?? 0,       color: '#7c3aed', icon: '✏️' },
                  { label: 'Graded',         value: summary?.gradedAttempts ?? 0,      color: '#16a34a', icon: '✅' },
                  { label: 'Flagged',        value: summary?.flaggedAttempts ?? 0,     color: '#dc2626', icon: '🚩' },
                  { label: 'Invalidated',    value: summary?.invalidatedAttempts ?? 0, color: '#6b7280', icon: '🗑️' },
                  { label: 'Open Incidents', value: summary?.openIncidents ?? 0,       color: '#d97706', icon: '⚠️' },
                ].map(s => (
                  <div key={s.label} className="card" style={{ textAlign: 'center' }}>
                    <div style={{ fontSize: 26, marginBottom: 4 }}>{s.icon}</div>
                    <div style={{ fontSize: 26, fontWeight: 800, color: s.color }}>{s.value}</div>
                    <div style={{ fontSize: 11, color: 'var(--text-muted)', marginTop: 2 }}>{s.label}</div>
                  </div>
                ))}
              </div>
              <FeatureInfoCard />
            </div>
          )}
        </div>
      )}

      {/* ══ TAB: Quiz Builder (US06 AC1) ══ */}
      {tab === 'manage' && isInstructor && (
        <div>
          {/* Course picker */}
          <div className="card" style={{ marginBottom: 16 }}>
            <div style={{ display: 'flex', gap: 10, alignItems: 'center' }}>
              <input className="form-control" type="number" style={{ width: 160 }}
                placeholder="Course ID"
                value={quizCourseId}
                onChange={e => { setQuizCourseId(e.target.value); if (e.target.value) loadQuizzes(e.target.value); }} />
              <span style={{ fontSize: 13, color: 'var(--text-muted)' }}>
                {quizzes.length > 0 ? `${quizzes.length} quiz${quizzes.length !== 1 ? 'zes' : ''} found` : 'Enter a course ID to load quizzes'}
              </span>
            </div>
          </div>

          {/* Quiz form */}
          {showQuizForm && (
            <div className="card" style={{ marginBottom: 16 }}>
              <h3 style={{ margin: '0 0 14px', fontSize: 15 }}>{editingQuiz ? 'Edit' : 'New'} Quiz</h3>
              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
                {/* Course ID field inside form so it's always required and visible */}
                <div>
                  <label className="form-label">
                    Course ID *{' '}
                    {!quizCourseId && <span style={{ color: '#dc2626', fontSize: 11 }}>⚠️ Required</span>}
                  </label>
                  <input
                    className="form-control"
                    type="number"
                    placeholder="Enter the Course ID this quiz belongs to"
                    value={quizCourseId}
                    style={{ borderColor: !quizCourseId ? '#dc2626' : undefined }}
                    onChange={e => {
                      setQuizCourseId(e.target.value);
                      if (e.target.value) loadQuizzes(e.target.value);
                    }}
                  />
                </div>
                <div><label className="form-label">Title *</label>
                  <input className="form-control" value={quizForm.title} onChange={e => setQuizForm(f => ({ ...f, title: e.target.value }))} /></div>
                <div><label className="form-label">Time Limit (minutes, 0=none)</label>
                  <input className="form-control" type="number" value={quizForm.timeLimitMinutes} onChange={e => setQuizForm(f => ({ ...f, timeLimitMinutes: Number(e.target.value) }))} /></div>
                <div><label className="form-label">Questions per Attempt (from bank)</label>
                  <input className="form-control" type="number" value={quizForm.questionsPerAttempt} onChange={e => setQuizForm(f => ({ ...f, questionsPerAttempt: Number(e.target.value) }))} /></div>
                <div><label className="form-label">Pass Score %</label>
                  <input className="form-control" type="number" value={quizForm.passScorePercent} onChange={e => setQuizForm(f => ({ ...f, passScorePercent: Number(e.target.value) }))} /></div>
                <div><label className="form-label">Max Attempts (0=unlimited)</label>
                  <input className="form-control" type="number" value={quizForm.maxAttempts} onChange={e => setQuizForm(f => ({ ...f, maxAttempts: Number(e.target.value) }))} /></div>
              </div>
              <div style={{ display: 'flex', gap: 20, marginTop: 14, flexWrap: 'wrap' }}>
                {[
                  { key: 'randomiseOptions', label: '🎲 Randomise answer order' },
                  { key: 'grantsCertification', label: '🏆 Grants certification on pass' },
                  { key: 'proctoringEnabled', label: '🔐 Proctoring enabled (identity check + incident monitoring)' },
                ].map(({ key, label }) => (
                  <label key={key} style={{ display: 'flex', alignItems: 'center', gap: 8, cursor: 'pointer', fontSize: 13 }}>
                    <input type="checkbox" checked={(quizForm as any)[key]}
                      onChange={e => setQuizForm(f => ({ ...f, [key]: e.target.checked }))} />
                    {label}
                  </label>
                ))}
              </div>
              <div style={{ display: 'flex', gap: 10, marginTop: 16 }}>
                <button className="btn btn-secondary" onClick={() => { setShowQuizForm(false); setEditingQuiz(null); }}>Cancel</button>
                <button className="btn btn-primary" onClick={saveQuiz}>💾 Save Quiz</button>
              </div>
            </div>
          )}

          {/* Quizzes list */}
          {quizzes.map(quiz => (
            <div key={quiz.id} className="card" style={{ marginBottom: 12 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
                <div>
                  <div style={{ fontWeight: 700, fontSize: 15 }}>{quiz.title}</div>
                  <div style={{ display: 'flex', gap: 10, marginTop: 6, flexWrap: 'wrap', fontSize: 12 }}>
                    <span>🏦 Bank: <strong>{quiz.totalQuestionsInBank}</strong> Qs</span>
                    <span>🎲 Per attempt: <strong>{quiz.questionsPerAttempt}</strong></span>
                    <span>⏱ {quiz.timeLimitMinutes > 0 ? `${quiz.timeLimitMinutes} min` : 'No limit'}</span>
                    <span>✅ Pass: <strong>{quiz.passScorePercent}%</strong></span>
                    <span>🔁 Max: <strong>{quiz.maxAttempts === 0 ? '∞' : quiz.maxAttempts}</strong></span>
                    {quiz.proctoringEnabled && <span style={{ color: '#dc2626', fontWeight: 700 }}>🔐 Proctored</span>}
                    {quiz.grantsCertification && <span style={{ color: '#16a34a' }}>🏆 Cert</span>}
                  </div>
                </div>
                <div style={{ display: 'flex', gap: 6 }}>
                  <button className="btn btn-secondary btn-sm" onClick={() => {
                    setSelectedQuiz(quiz); loadQuestions(quiz.id);
                    setShowQuizForm(false);
                  }}>
                    {selectedQuiz?.id === quiz.id ? '▲ Close Bank' : '📝 Question Bank'}
                  </button>
                  <button className="btn btn-secondary btn-sm" onClick={() => {
                    setEditingQuiz(quiz);
                    setQuizForm({ courseId: quiz.courseId, title: quiz.title, description: quiz.description || '',
                      timeLimitMinutes: quiz.timeLimitMinutes, questionsPerAttempt: quiz.questionsPerAttempt,
                      passScorePercent: quiz.passScorePercent, maxAttempts: quiz.maxAttempts,
                      randomiseOptions: quiz.randomiseOptions, grantsCertification: quiz.grantsCertification,
                      proctoringEnabled: quiz.proctoringEnabled });
                    setShowQuizForm(true);
                  }}>Edit</button>
                </div>
              </div>

              {/* Question bank panel */}
              {selectedQuiz?.id === quiz.id && (
                <div style={{ marginTop: 14, borderTop: '1px solid var(--border)', paddingTop: 14 }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
                    <h4 style={{ margin: 0, fontSize: 13 }}>📦 Question Bank ({questions.length} questions)</h4>
                    <button className="btn btn-primary btn-sm" onClick={() => setShowQuestionForm(true)}>+ Add Question</button>
                  </div>

                  {showQuestionForm && (
                    <div style={{ background: '#f8fafc', borderRadius: 8, padding: 16, marginBottom: 14 }}>
                      <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10, marginBottom: 10 }}>
                        <div><label className="form-label">Type</label>
                          <select className="form-control" value={questionForm.questionType}
                            onChange={e => setQuestionForm(f => ({ ...f, questionType: e.target.value as any }))}>
                            {['MULTIPLE_CHOICE', 'MULTI_SELECT', 'TRUE_FALSE', 'SHORT_ANSWER'].map(t =>
                              <option key={t} value={t}>{t.replace('_', ' ')}</option>)}
                          </select></div>
                        <div><label className="form-label">Points</label>
                          <input className="form-control" type="number" value={questionForm.points}
                            onChange={e => setQuestionForm(f => ({ ...f, points: Number(e.target.value) }))} /></div>
                      </div>
                      <div style={{ marginBottom: 10 }}><label className="form-label">Question Stem *</label>
                        <textarea className="form-control" rows={2} value={questionForm.stem}
                          onChange={e => setQuestionForm(f => ({ ...f, stem: e.target.value }))} /></div>
                      {questionForm.questionType !== 'SHORT_ANSWER' && (
                        <div style={{ marginBottom: 10 }}>
                          <label className="form-label">Answer Options (check correct ones)</label>
                          {questionForm.options.map((opt, i) => (
                            <div key={i} style={{ display: 'flex', gap: 8, marginBottom: 6, alignItems: 'center' }}>
                              <input type={questionForm.questionType === 'MULTI_SELECT' ? 'checkbox' : 'radio'}
                                checked={opt.correct}
                                onChange={() => setQuestionForm(f => ({
                                  ...f, options: f.options.map((o, j) => ({
                                    ...o, correct: questionForm.questionType === 'MULTI_SELECT'
                                      ? (j === i ? !o.correct : o.correct)
                                      : j === i
                                  }))
                                }))} />
                              <input className="form-control" placeholder={`Option ${i + 1}`} value={opt.optionText}
                                onChange={e => setQuestionForm(f => ({ ...f, options: f.options.map((o, j) => j === i ? { ...o, optionText: e.target.value } : o) }))} />
                            </div>
                          ))}
                        </div>
                      )}
                      <div style={{ marginBottom: 10 }}><label className="form-label">Explanation (shown after submission)</label>
                        <input className="form-control" value={questionForm.explanation}
                          onChange={e => setQuestionForm(f => ({ ...f, explanation: e.target.value }))} /></div>
                      <div style={{ display: 'flex', gap: 8 }}>
                        <button className="btn btn-secondary btn-sm" onClick={() => setShowQuestionForm(false)}>Cancel</button>
                        <button className="btn btn-primary btn-sm" onClick={saveQuestion}>Add to Bank</button>
                      </div>
                    </div>
                  )}

                  {questions.length === 0 ? (
                    <div style={{ color: 'var(--text-muted)', fontSize: 13, padding: '8px 0' }}>No questions in bank yet</div>
                  ) : (
                    questions.map((q, i) => (
                      <div key={q.id} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', padding: '8px 0', borderBottom: '1px solid var(--border)' }}>
                        <div style={{ flex: 1 }}>
                          <div style={{ fontSize: 13, fontWeight: 500 }}>{i + 1}. {q.stem}</div>
                          <div style={{ fontSize: 11, color: 'var(--text-muted)', marginTop: 2 }}>
                            {q.questionType.replace('_', ' ')} · {q.points}pt{q.points !== 1 ? 's' : ''}
                            {q.bankTag && ` · Tag: ${q.bankTag}`}
                          </div>
                          {q.options.filter(o => o.correct).map(o => (
                            <div key={o.id} style={{ fontSize: 11, color: '#16a34a', marginTop: 2 }}>✓ {o.optionText}</div>
                          ))}
                        </div>
                        <button className="btn btn-danger btn-sm" style={{ fontSize: 10 }} onClick={() => removeQuestion(q.id)}>✕</button>
                      </div>
                    ))
                  )}
                </div>
              )}
            </div>
          ))}
        </div>
      )}

      {/* ══ TAB: Take Quiz (learner view) ══ */}
      {tab === 'take' && (
        <div>
          {/* Identity confirmation modal */}
          {showIdentityForm && (
            <div className="modal-overlay">
              <div className="modal" style={{ maxWidth: 500, width: '95%' }}>
                <div className="modal-header">
                  <h2 className="modal-title">🔐 Identity Confirmation Required</h2>
                </div>
                <div style={{ marginBottom: 14, padding: '10px 14px', background: '#fffbeb', border: '1px solid #fde68a', borderRadius: 8, fontSize: 13 }}>
                  This is a proctored assessment. You must confirm your identity before proceeding.
                </div>
                <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
                  <div><label className="form-label">Your Full Name (as registered) *</label>
                    <input className="form-control" placeholder="Type your full name exactly as registered"
                      value={identityName} onChange={e => setIdentityName(e.target.value)} /></div>
                  <label style={{ display: 'flex', alignItems: 'flex-start', gap: 10, cursor: 'pointer', fontSize: 13 }}>
                    <input type="checkbox" checked={identityDeclaration} onChange={e => setIdentityDeclaration(e.target.checked)} style={{ marginTop: 2 }} />
                    I confirm that I am the person registered with this account and that this is my own work
                  </label>
                </div>
                <div style={{ display: 'flex', gap: 10, marginTop: 16 }}>
                  <button className="btn btn-secondary" onClick={() => { setShowIdentityForm(false); setPendingProctoredQuizId(null); }}>Cancel</button>
                  <button className="btn btn-primary" disabled={!identityName || !identityDeclaration} onClick={startProctoredQuiz}>
                    Confirm & Start
                  </button>
                </div>
              </div>
            </div>
          )}

          {/* Active attempt */}
          {activeAttempt && activeAttempt.questions ? (
            <div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 20 }}>
                <div>
                  <h2 style={{ margin: 0 }}>{activeAttempt.quizTitle}</h2>
                  <div style={{ fontSize: 12, color: 'var(--text-muted)', marginTop: 4 }}>
                    Attempt #{activeAttempt.attemptNumber} · {activeAttempt.questions.length} questions
                  </div>
                </div>
                {timeLeft !== null && (
                  <div style={{
                    padding: '8px 20px', borderRadius: 8, fontWeight: 800, fontSize: 20,
                    background: timeLeft < 120 ? '#fef2f2' : '#f0fdf4',
                    color: timeLeft < 120 ? '#dc2626' : '#16a34a',
                    border: `2px solid ${timeLeft < 120 ? '#dc2626' : '#16a34a'}`,
                  }}>
                    ⏱ {fmtTime(timeLeft)}
                  </div>
                )}
              </div>
              {activeAttempt.hasIncident && (
                <div className="alert alert-danger" style={{ marginBottom: 16 }}>
                  ⚠️ An incident has been flagged on this attempt. You may still complete and submit.
                </div>
              )}
              {activeAttempt.questions.map((q: DeliveredQuestion, qi: number) => (
                <div key={q.id} className="card" style={{ marginBottom: 14 }}>
                  <div style={{ fontWeight: 600, fontSize: 14, marginBottom: 12 }}>
                    {qi + 1}. {q.stem}
                    <span style={{ marginLeft: 8, fontSize: 11, color: 'var(--text-muted)', fontWeight: 400 }}>({q.points}pt)</span>
                  </div>
                  {q.questionType === 'SHORT_ANSWER' ? (
                    <textarea className="form-control" rows={3} placeholder="Your answer..."
                      onChange={e => setAnswers(prev => ({ ...prev, [q.id]: { questionId: q.id, textAnswer: e.target.value } }))} />
                  ) : (
                    q.options.map(opt => {
                      const selectedIds = answers[q.id]?.selectedOptionIds || '';
                      const isSelected = selectedIds.split(',').includes(String(opt.id));
                      return (
                        <label key={opt.id} style={{
                          display: 'flex', alignItems: 'center', gap: 12, padding: '10px 14px', borderRadius: 8, marginBottom: 6, cursor: 'pointer',
                          background: isSelected ? 'var(--primary)15' : 'var(--bg)',
                          border: `1.5px solid ${isSelected ? 'var(--primary)' : 'var(--border)'}`,
                          transition: 'all 0.15s',
                        }}>
                          <input
                            type={q.questionType === 'MULTI_SELECT' ? 'checkbox' : 'radio'}
                            checked={isSelected}
                            onChange={() => handleAnswer(q.id, opt.id, q.questionType)}
                          />
                          {opt.optionText}
                        </label>
                      );
                    })
                  )}
                </div>
              ))}
              <div style={{ display: 'flex', justifyContent: 'flex-end', marginTop: 8 }}>
                <button className="btn btn-primary" style={{ padding: '12px 32px', fontSize: 15 }}
                  onClick={handleSubmit} disabled={submitting}>
                  {submitting ? '⏳ Submitting...' : '📤 Submit Quiz'}
                </button>
              </div>
            </div>
          ) : resultAttempt ? (
            // Result screen
            <div className="card" style={{ maxWidth: 560, margin: '0 auto' }}>
              <div style={{ textAlign: 'center', marginBottom: 20 }}>
                <div style={{ fontSize: 56 }}>{resultAttempt.passed ? '🎉' : '😔'}</div>
                <h2 style={{ margin: '8px 0', color: resultAttempt.passed ? '#16a34a' : '#dc2626' }}>
                  {resultAttempt.passed ? 'Congratulations! You Passed!' : 'Not Quite — Keep Trying!'}
                </h2>
                <div style={{ fontSize: 42, fontWeight: 900, color: resultAttempt.passed ? '#16a34a' : '#dc2626' }}>
                  {resultAttempt.scorePercent?.toFixed(1)}%
                </div>
                <div style={{ fontSize: 13, color: 'var(--text-muted)', marginTop: 4 }}>
                  {resultAttempt.rawScore} / {resultAttempt.maxScore} points
                </div>
              </div>
              {resultAttempt.hasIncident && (
                <div className="alert alert-danger" style={{ marginBottom: 16 }}>
                  🚩 This attempt has been flagged for review due to a proctoring incident
                </div>
              )}
              <div style={{ background: '#f8fafc', borderRadius: 8, padding: '12px 16px', marginBottom: 16 }}>
                <div style={{ fontSize: 11, color: 'var(--text-muted)', marginBottom: 4 }}>Result Integrity</div>
                <div style={{ fontFamily: 'monospace', fontSize: 11, wordBreak: 'break-all', color: '#374151' }}>
                  🔒 SHA-256: {resultAttempt.resultHash}
                </div>
              </div>
              {resultAttempt.answers && (
                <div>
                  <h4 style={{ marginBottom: 10 }}>Answer Review</h4>
                  {resultAttempt.answers.map((a, i) => (
                    <div key={a.questionId} style={{ padding: '8px 0', borderBottom: '1px solid var(--border)' }}>
                      <div style={{ fontSize: 12, fontWeight: 600 }}>{i + 1}. {a.questionStem}</div>
                      <div style={{ fontSize: 12, color: a.correct ? '#16a34a' : '#dc2626', marginTop: 4 }}>
                        {a.correct ? '✅' : '❌'} {a.pointsAwarded}/{(resultAttempt.maxScore || 1)} pts
                      </div>
                      {a.explanation && <div style={{ fontSize: 11, color: 'var(--text-muted)', marginTop: 2 }}>💡 {a.explanation}</div>}
                    </div>
                  ))}
                </div>
              )}
              <button className="btn btn-primary" style={{ width: '100%', marginTop: 16 }} onClick={() => setResultAttempt(null)}>
                Done
              </button>
            </div>
          ) : (
            // Quiz picker
            <div>
              <div className="card" style={{ marginBottom: 16 }}>
                <h3 style={{ margin: '0 0 12px', fontSize: 15 }}>Start a Quiz</h3>
                <div style={{ display: 'flex', gap: 10 }}>
                  <input className="form-control" type="number" style={{ width: 160 }}
                    placeholder="Quiz ID" value={takeQuizId} onChange={e => setTakeQuizId(e.target.value)} />
                  <button className="btn btn-primary" disabled={!takeQuizId} onClick={() => startQuiz(Number(takeQuizId))}>
                    Start Quiz →
                  </button>
                </div>
              </div>
              {myAttempts.length > 0 && (
                <div className="card" style={{ padding: 0 }}>
                  <div style={{ padding: '14px 20px', borderBottom: '1px solid var(--border)', fontWeight: 700 }}>My Attempts</div>
                  <div className="table-wrapper">
                    <table>
                      <thead><tr><th>Quiz</th><th>Attempt</th><th>Status</th><th>Score</th><th>Passed</th><th>Hash</th><th>Submitted</th></tr></thead>
                      <tbody>
                        {myAttempts.map(a => (
                          <tr key={a.id}>
                            <td><strong>{a.quizTitle}</strong></td>
                            <td>#{a.attemptNumber}</td>
                            <td><StatusBadge status={a.status} /></td>
                            <td>{a.scorePercent != null ? `${a.scorePercent.toFixed(1)}%` : '—'}</td>
                            <td style={{ color: a.passed ? '#16a34a' : a.passed === false ? '#dc2626' : 'var(--text-muted)', fontWeight: 700 }}>
                              {a.passed == null ? '—' : a.passed ? '✅ Yes' : '❌ No'}
                            </td>
                            <td style={{ fontSize: 10, fontFamily: 'monospace', color: 'var(--text-muted)' }}>
                              {a.resultHash ? a.resultHash.slice(0, 12) + '…' : '—'}
                            </td>
                            <td style={{ fontSize: 12 }}>{fmtDT(a.submittedAt)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}
            </div>
          )}
        </div>
      )}

      {/* ══ TAB: Results (US06 AC3) ══ */}
      {tab === 'results' && isInstructor && (
        <div>
          <div className="card" style={{ marginBottom: 16 }}>
            <div style={{ display: 'flex', gap: 10, alignItems: 'center' }}>
              <input className="form-control" type="number" style={{ width: 160 }}
                placeholder="Quiz ID" value={resultQuizId}
                onChange={e => { setResultQuizId(e.target.value); if (e.target.value) loadAttemptsByQuiz(e.target.value); }} />
              <span style={{ fontSize: 13, color: 'var(--text-muted)' }}>{attempts.length} attempt{attempts.length !== 1 ? 's' : ''}</span>
            </div>
          </div>
          {attempts.length === 0 ? (
            <div className="card"><div className="empty-state"><div className="empty-icon">📋</div><div className="empty-title">Enter a Quiz ID above</div></div></div>
          ) : (
            <div className="card" style={{ padding: 0 }}>
              <div className="table-wrapper">
                <table>
                  <thead>
                    <tr><th>Learner</th><th>Att#</th><th>Status</th><th>Score</th><th>Pass?</th><th>Identity</th><th>🚩</th><th>Hash</th><th>Submitted</th><th>Actions</th></tr>
                  </thead>
                  <tbody>
                    {attempts.map(a => (
                      <React.Fragment key={a.id}>
                        <tr style={{ background: a.hasIncident ? '#fff5f5' : a.status === 'INVALIDATED' ? '#f9fafb' : undefined }}>
                          <td><strong>{a.userName}</strong></td>
                          <td>#{a.attemptNumber}</td>
                          <td><StatusBadge status={a.status} /></td>
                          <td>
                            {a.scorePercent != null
                              ? <ScoreBar pct={a.scorePercent} pass={a.passScorePercent || 70} />
                              : <span style={{ color: 'var(--text-muted)' }}>—</span>}
                          </td>
                          <td style={{ fontWeight: 700, color: a.passed ? '#16a34a' : a.passed === false ? '#dc2626' : 'var(--text-muted)' }}>
                            {a.passed == null ? '—' : a.passed ? '✅' : '❌'}
                          </td>
                          <td style={{ fontSize: 11, color: a.identityConfirmed ? '#16a34a' : '#6b7280' }}>
                            {a.identityConfirmed ? '✅ Confirmed' : '—'}
                          </td>
                          <td>
                            {a.hasIncident
                              ? <span style={{ color: '#dc2626', fontWeight: 700 }}>🚩 {a.incidentCount}</span>
                              : <span style={{ color: 'var(--text-muted)' }}>—</span>}
                          </td>
                          <td>
                            {a.resultHash
                              ? <span style={{ fontFamily: 'monospace', fontSize: 10, color: a.hashValid === false ? '#dc2626' : '#16a34a' }} title={a.resultHash}>
                                  {a.hashValid === false ? '⚠️' : '🔒'} {a.resultHash.slice(0, 10)}…
                                </span>
                              : <span style={{ color: 'var(--text-muted)' }}>—</span>}
                          </td>
                          <td style={{ fontSize: 12 }}>{fmtDT(a.submittedAt)}</td>
                          <td>
                            <div style={{ display: 'flex', gap: 4, flexWrap: 'wrap' }}>
                              {a.resultHash && <button className="btn btn-secondary btn-sm" style={{ fontSize: 10 }} onClick={() => verifyHash(a.id)}>Verify Hash</button>}
                              {isAdmin && a.status !== 'INVALIDATED' && (
                                <button className="btn btn-danger btn-sm" style={{ fontSize: 10 }} onClick={() => invalidateAttempt(a.id)}>Invalidate</button>
                              )}
                              <button className="btn btn-secondary btn-sm" style={{ fontSize: 10 }} onClick={() => setSelectedAttempt(selectedAttempt?.id === a.id ? null : a)}>
                                {selectedAttempt?.id === a.id ? 'Close' : 'Detail'}
                              </button>
                            </div>
                          </td>
                        </tr>
                        {selectedAttempt?.id === a.id && (
                          <tr><td colSpan={10} style={{ background: '#f8fafc', padding: '16px 20px' }}>
                            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill,minmax(200px,1fr))', gap: 10 }}>
                              {[
                                { label: 'Raw Score',       value: `${a.rawScore} / ${a.maxScore}` },
                                { label: 'Result Hash',     value: a.resultHash ? a.resultHash.slice(0, 24) + '…' : '—' },
                                { label: 'Hash Valid',      value: a.hashValid === false ? '⚠️ MISMATCH' : a.hashValid ? '✅ OK' : 'Not verified' },
                                { label: 'Identity Name',   value: a.identityNameGiven || '—' },
                                { label: 'Incidents',       value: String(a.incidentCount) },
                                { label: 'Invalidated By',  value: a.invalidatedBy || '—' },
                              ].map(({ label, value }) => (
                                <div key={label} style={{ background: '#fff', borderRadius: 6, padding: '8px 12px', border: '1px solid var(--border)' }}>
                                  <div style={{ fontSize: 10, color: 'var(--text-muted)' }}>{label}</div>
                                  <div style={{ fontWeight: 600, fontSize: 13, fontFamily: label.includes('Hash') ? 'monospace' : 'inherit' }}>{value}</div>
                                </div>
                              ))}
                            </div>
                            {a.invalidationReason && (
                              <div style={{ marginTop: 10, padding: '8px 12px', background: '#fef2f2', borderRadius: 6, fontSize: 13, color: '#dc2626' }}>
                                Invalidation reason: {a.invalidationReason}
                              </div>
                            )}
                          </td></tr>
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

      {/* ══ TAB: Incidents (US06 AC2) ══ */}
      {tab === 'incidents' && isInstructor && (
        <div>
          {incidents.length === 0 ? (
            <div className="card"><div className="empty-state">
              <div className="empty-icon">✅</div>
              <div className="empty-title">No open incidents</div>
              <div className="empty-desc">All proctoring incidents have been resolved</div>
            </div></div>
          ) : (
            incidents.map(inc => (
              <div key={inc.id} className="card" style={{ marginBottom: 12, border: `1px solid ${inc.severity === 'HIGH' ? '#dc2626' : inc.severity === 'MEDIUM' ? '#d97706' : '#e5e7eb'}` }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: 10 }}>
                  <div>
                    <div style={{ fontWeight: 700, fontSize: 14 }}>{INCIDENT_LABELS[inc.incidentType] || inc.incidentType}</div>
                    <div style={{ fontSize: 12, color: 'var(--text-muted)', marginTop: 2 }}>
                      {inc.userName} · {inc.quizTitle} · {fmtDT(inc.occurredAt)}
                    </div>
                  </div>
                  <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
                    <span style={{
                      fontSize: 11, fontWeight: 700, padding: '2px 8px', borderRadius: 4,
                      background: inc.severity === 'HIGH' ? '#fef2f2' : inc.severity === 'MEDIUM' ? '#fffbeb' : '#f9fafb',
                      color: inc.severity === 'HIGH' ? '#dc2626' : inc.severity === 'MEDIUM' ? '#d97706' : '#6b7280',
                    }}>{inc.severity}</span>
                    {inc.autoDetected && <span style={{ fontSize: 11, color: 'var(--text-muted)', border: '1px solid var(--border)', borderRadius: 4, padding: '1px 6px' }}>Auto-detected</span>}
                  </div>
                </div>
                <div style={{ fontSize: 13, color: '#374151', marginBottom: 10 }}>{inc.description}</div>
                {resolvingId === inc.id ? (
                  <div style={{ display: 'flex', gap: 8 }}>
                    <input className="form-control" placeholder="Resolution notes..." value={resolveNotes}
                      onChange={e => setResolveNotes(e.target.value)} />
                    <button className="btn btn-success btn-sm" onClick={() => resolveIncident(inc.id)}>Confirm</button>
                    <button className="btn btn-secondary btn-sm" onClick={() => setResolvingId(null)}>Cancel</button>
                  </div>
                ) : (
                  <button className="btn btn-success btn-sm" onClick={() => { setResolvingId(inc.id); setResolveNotes(''); }}>
                    ✅ Resolve Incident
                  </button>
                )}
              </div>
            ))
          )}
        </div>
      )}
    </div>
  );
};

export default Assessments;
