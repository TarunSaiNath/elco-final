import React, { useEffect, useState, useCallback } from 'react';
import { sessionApi } from '../api/sessionApi';
import { enrollmentApi } from '../api/enrollmentApi';
import {
  CourseSession, SessionTemplate, AttendanceRecord,
  SurveyResult, AttendanceStatus, CreateSessionTemplateRequest,
} from '../types';
import { useAuth } from '../context/AuthContext';

// ── Helpers ───────────────────────────────────────────────────────────────────
const fmtDT = (s: string) =>
  new Date(s).toLocaleString('en-US', {
    month: 'short', day: 'numeric', year: 'numeric', hour: '2-digit', minute: '2-digit',
  });

const stars = (n: number) => '★'.repeat(Math.round(n)) + '☆'.repeat(5 - Math.round(n));

const statusBadge: Record<string, string> = {
  SCHEDULED: 'badge-primary',
  IN_PROGRESS: 'badge-warning',
  COMPLETED: 'badge-success',
  CANCELLED: 'badge-danger',
};

const attBadge: Record<AttendanceStatus, string> = {
  PRESENT: 'badge-success',
  LATE: 'badge-warning',
  ABSENT: 'badge-secondary',
  NO_SHOW: 'badge-danger',
  EXCUSED: 'badge-primary',
};

// ── Sub-components ────────────────────────────────────────────────────────────

interface AlertProps { type: string; text: string; onClose: () => void; }
const Alert: React.FC<AlertProps> = ({ type, text, onClose }) => (
  <div className={`alert alert-${type}`} style={{ marginBottom: 16, position: 'relative' }}>
    {text}
    <button style={{ position: 'absolute', right: 12, top: 8, background: 'none', border: 'none', cursor: 'pointer', fontSize: 16 }}
      onClick={onClose}>✕</button>
  </div>
);

// ── Main Component ────────────────────────────────────────────────────────────
type Tab = 'sessions' | 'templates' | 'attendance' | 'surveys';

const Sessions: React.FC = () => {
  const { user } = useAuth();
  const isInstructor = user?.roles.includes('ROLE_INSTRUCTOR') || user?.roles.includes('ROLE_ADMIN');

  const [tab, setTab] = useState<Tab>('sessions');
  const [msg, setMsg] = useState<{ type: string; text: string } | null>(null);

  // Sessions state
  const [sessions, setSessions] = useState<CourseSession[]>([]);
  const [loading, setLoading] = useState(true);

  // Template state
  const [templates, setTemplates] = useState<SessionTemplate[]>([]);
  const [showTplModal, setShowTplModal] = useState(false);
  const [editTpl, setEditTpl] = useState<SessionTemplate | null>(null);
  const [tplForm, setTplForm] = useState<CreateSessionTemplateRequest>({
    name: '', description: '', agenda: '', materials: '',
    defaultCapacity: 30, defaultDurationHours: 2, virtual: false, defaultLocation: '', notes: '',
  });

  // Create session state
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [sessionForm, setSessionForm] = useState({
    courseId: '', instructorId: '', templateId: '',
    startDate: '', endDate: '', location: '', virtual: false,
    virtualLink: '', capacity: 30, notes: '', agenda: '', materials: '',
  });

  // Attendance state
  const [selectedSessionForAtt, setSelectedSessionForAtt] = useState<CourseSession | null>(null);
  const [attendance, setAttendance] = useState<AttendanceRecord[]>([]);
  const [attLoading, setAttLoading] = useState(false);
  const [checkInCode, setCheckInCode] = useState('');
  const [checkInUserId, setCheckInUserId] = useState('');

  // Survey state
  const [selectedSessionForSurvey, setSelectedSessionForSurvey] = useState<CourseSession | null>(null);
  const [surveyResult, setSurveyResult] = useState<SurveyResult | null>(null);
  const [surveyLoading, setSurveyLoading] = useState(false);

  const flash = (type: string, text: string) => {
    setMsg({ type, text });
    setTimeout(() => setMsg(null), 5000);
  };

  // ── Load sessions ────────────────────────────────────────────────────────
  const loadSessions = useCallback(async () => {
    setLoading(true);
    try {
      const res = await sessionApi.getUpcoming();
      if (res.success) setSessions(res.data);
    } finally {
      setLoading(false);
    }
  }, []);

  const loadTemplates = useCallback(async () => {
    const res = await sessionApi.getTemplates();
    if (res.success) setTemplates(res.data);
  }, []);

  useEffect(() => { loadSessions(); }, [loadSessions]);
  useEffect(() => { if (tab === 'templates') loadTemplates(); }, [tab, loadTemplates]);

  // ── Session actions ──────────────────────────────────────────────────────
  const handleEnroll = async (sessionId: number) => {
    try {
      const res = await enrollmentApi.enroll(sessionId);
      if (res.success) flash('success', res.message || 'Enrolled successfully!');
    } catch (err: any) {
      flash('danger', err.response?.data?.error || 'Enrollment failed');
    }
  };

  const handleCancel = async (sessionId: number) => {
    if (!window.confirm('Cancel this session?')) return;
    try {
      const res = await sessionApi.cancel(sessionId);
      if (res.success) {
        setSessions(prev => prev.map(s => s.id === sessionId ? { ...s, status: 'CANCELLED' as const } : s));
        flash('success', 'Session cancelled');
      }
    } catch (err: any) { flash('danger', err.response?.data?.error || 'Failed'); }
  };

  const handleComplete = async (sessionId: number) => {
    try {
      const res = await sessionApi.complete(sessionId);
      if (res.success) {
        setSessions(prev => prev.map(s => s.id === sessionId ? res.data : s));
        flash('success', 'Session completed — surveys dispatched automatically');
      }
    } catch (err: any) { flash('danger', err.response?.data?.error || 'Failed'); }
  };

  const handleGenerateCode = async (sessionId: number) => {
    try {
      const res = await sessionApi.generateAttendanceCode(sessionId);
      if (res.success) {
        setSessions(prev => prev.map(s => s.id === sessionId ? res.data : s));
        flash('success', `Attendance code: ${res.data.attendanceCode}`);
      }
    } catch (err: any) { flash('danger', err.response?.data?.error || 'Failed'); }
  };

  // ── Create session ───────────────────────────────────────────────────────
  const handleCreateSession = async () => {
    try {
      const res = await sessionApi.create({
        courseId: Number(sessionForm.courseId),
        instructorId: sessionForm.instructorId ? Number(sessionForm.instructorId) : undefined,
        templateId: sessionForm.templateId ? Number(sessionForm.templateId) : undefined,
        startDate: sessionForm.startDate,
        endDate: sessionForm.endDate,
        location: sessionForm.location || undefined,
        virtual: sessionForm.virtual,
        virtualLink: sessionForm.virtualLink || undefined,
        capacity: sessionForm.capacity,
        notes: sessionForm.notes || undefined,
        agenda: sessionForm.agenda || undefined,
        materials: sessionForm.materials || undefined,
      });
      if (res.success) {
        setSessions(prev => [res.data, ...prev]);
        setShowCreateModal(false);
        flash('success', 'Session created');
      }
    } catch (err: any) { flash('danger', err.response?.data?.error || 'Failed to create session'); }
  };

  // When template selected, auto-fill agenda/materials
  const handleTemplateChange = (tplId: string) => {
    const tpl = templates.find(t => t.id === Number(tplId));
    setSessionForm(f => ({
      ...f,
      templateId: tplId,
      agenda: tpl?.agenda || f.agenda,
      materials: tpl?.materials || f.materials,
      capacity: tpl?.defaultCapacity || f.capacity,
      location: tpl?.defaultLocation || f.location,
    }));
  };

  // ── Template CRUD ────────────────────────────────────────────────────────
  const openNewTpl = () => {
    setEditTpl(null);
    setTplForm({ name: '', description: '', agenda: '', materials: '', defaultCapacity: 30, defaultDurationHours: 2, virtual: false, defaultLocation: '', notes: '' });
    setShowTplModal(true);
  };
  const openEditTpl = (t: SessionTemplate) => {
    setEditTpl(t);
    setTplForm({ name: t.name, description: t.description || '', agenda: t.agenda || '', materials: t.materials || '', defaultCapacity: t.defaultCapacity || 30, defaultDurationHours: t.defaultDurationHours || 2, virtual: t.virtual, defaultLocation: t.defaultLocation || '', notes: t.notes || '' });
    setShowTplModal(true);
  };
  const saveTpl = async () => {
    try {
      const res = editTpl
        ? await sessionApi.updateTemplate(editTpl.id, tplForm)
        : await sessionApi.createTemplate(tplForm);
      if (res.success) {
        await loadTemplates();
        setShowTplModal(false);
        flash('success', editTpl ? 'Template updated' : 'Template created');
      }
    } catch (err: any) { flash('danger', err.response?.data?.error || 'Failed'); }
  };
  const deleteTpl = async (id: number) => {
    if (!window.confirm('Deactivate this template?')) return;
    try {
      await sessionApi.deleteTemplate(id);
      await loadTemplates();
      flash('success', 'Template deactivated');
    } catch (err: any) { flash('danger', 'Failed'); }
  };

  // ── Attendance ───────────────────────────────────────────────────────────
  const openAttendance = async (session: CourseSession) => {
    setSelectedSessionForAtt(session);
    setTab('attendance');
    setAttLoading(true);
    try {
      const res = await sessionApi.getAttendance(session.id);
      if (res.success) setAttendance(res.data);
    } finally { setAttLoading(false); }
  };

  const handleMarkAttendance = async (userId: number, status: AttendanceStatus) => {
    if (!selectedSessionForAtt) return;
    try {
      const res = await sessionApi.markAttendance(selectedSessionForAtt.id, { userId, status });
      if (res.success) {
        setAttendance(prev => prev.map(a => a.userId === userId ? res.data : a));
        flash('success', 'Attendance updated');
      }
    } catch (err: any) { flash('danger', 'Failed to update attendance'); }
  };

  const handleSelfCheckIn = async () => {
    if (!selectedSessionForAtt || !checkInCode || !checkInUserId) return;
    try {
      const res = await sessionApi.checkIn(selectedSessionForAtt.id, Number(checkInUserId), checkInCode);
      if (res.success) {
        setAttendance(prev => {
          const exists = prev.find(a => a.userId === res.data.userId);
          return exists ? prev.map(a => a.userId === res.data.userId ? res.data : a) : [...prev, res.data];
        });
        flash('success', 'Checked in!');
        setCheckInCode('');
        setCheckInUserId('');
      }
    } catch (err: any) { flash('danger', err.response?.data?.error || 'Invalid code'); }
  };

  // ── Surveys ──────────────────────────────────────────────────────────────
  const openSurveys = async (session: CourseSession) => {
    setSelectedSessionForSurvey(session);
    setTab('surveys');
    setSurveyLoading(true);
    try {
      const res = await sessionApi.getSurveyResults(session.id);
      if (res.success) setSurveyResult(res.data);
    } finally { setSurveyLoading(false); }
  };

  const handleSendSurvey = async (sessionId: number) => {
    try {
      await sessionApi.sendSurveys(sessionId);
      setSessions(prev => prev.map(s => s.id === sessionId ? { ...s, surveySent: true } : s));
      flash('success', 'Surveys dispatched to all attendees');
    } catch (err: any) { flash('danger', 'Failed to send surveys'); }
  };

  if (loading) return <div className="loading-container"><div className="spinner"></div></div>;

  // ── Render ───────────────────────────────────────────────────────────────
  return (
    <div>
      {/* Header */}
      <div className="page-header">
        <div>
          <h1 className="page-title">Session Management</h1>
          <p className="page-subtitle">Instructor-led training sessions — create, track attendance, collect surveys</p>
        </div>
        {isInstructor && (
          <div style={{ display: 'flex', gap: 10 }}>
            <button className="btn btn-secondary" onClick={() => setTab('templates')}>
              📋 Templates
            </button>
            <button className="btn btn-primary" onClick={() => { loadTemplates(); setShowCreateModal(true); }}>
              + New Session
            </button>
          </div>
        )}
      </div>

      {msg && <Alert type={msg.type} text={msg.text} onClose={() => setMsg(null)} />}

      {/* Tabs */}
      <div style={{ display: 'flex', gap: 4, marginBottom: 20, borderBottom: '2px solid var(--border)' }}>
        {(['sessions', 'templates', 'attendance', 'surveys'] as Tab[]).map(t => (
          <button key={t} onClick={() => setTab(t)} style={{
            padding: '8px 20px', background: 'none', border: 'none', cursor: 'pointer',
            fontWeight: tab === t ? 700 : 400, color: tab === t ? 'var(--primary)' : 'var(--text-muted)',
            borderBottom: tab === t ? '2px solid var(--primary)' : '2px solid transparent',
            marginBottom: -2, textTransform: 'capitalize',
          }}>
            {t === 'sessions' ? '📅 Sessions' : t === 'templates' ? '📋 Templates' : t === 'attendance' ? '✅ Attendance' : '⭐ Surveys'}
          </button>
        ))}
      </div>

      {/* ── TAB: Sessions ── */}
      {tab === 'sessions' && (
        <div className="card" style={{ padding: 0 }}>
          {sessions.length === 0 ? (
            <div className="empty-state">
              <div className="empty-icon">📅</div>
              <div className="empty-title">No upcoming sessions</div>
              <div className="empty-desc">Check back later or create a new session</div>
            </div>
          ) : (
            <div className="table-wrapper">
              <table>
                <thead>
                  <tr>
                    <th>Course</th>
                    <th>Instructor</th>
                    <th>Template</th>
                    <th>Start</th>
                    <th>End</th>
                    <th>Location</th>
                    <th>Seats</th>
                    <th>Survey</th>
                    <th>Status</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {sessions.map(s => (
                    <tr key={s.id}>
                      <td><strong>{s.courseTitle}</strong></td>
                      <td>{s.instructorName || '—'}</td>
                      <td>{s.templateName
                        ? <span className="badge badge-secondary" style={{ fontSize: 11 }}>{s.templateName}</span>
                        : <span style={{ color: 'var(--text-muted)' }}>—</span>}
                      </td>
                      <td style={{ whiteSpace: 'nowrap' }}>{fmtDT(s.startDate)}</td>
                      <td style={{ whiteSpace: 'nowrap' }}>{fmtDT(s.endDate)}</td>
                      <td>{s.virtual ? <span style={{ color: 'var(--primary)' }}>🌐 Virtual</span> : s.location || '—'}</td>
                      <td>
                        <span style={{ color: s.availableSeats === 0 ? 'var(--danger)' : 'var(--success)', fontWeight: 600 }}>
                          {s.availableSeats}/{s.capacity}
                        </span>
                      </td>
                      <td>
                        {s.surveySent
                          ? <span title={`${s.surveyResponseCount} responses`} style={{ color: 'var(--success)' }}>
                              ✓ {s.avgSurveyRating ? `${s.avgSurveyRating.toFixed(1)}★` : 'Sent'}
                            </span>
                          : <span style={{ color: 'var(--text-muted)' }}>—</span>}
                      </td>
                      <td><span className={`badge ${statusBadge[s.status] || 'badge-secondary'}`}>{s.status}</span></td>
                      <td>
                        <div style={{ display: 'flex', gap: 4, flexWrap: 'wrap' }}>
                          {!isInstructor && s.status === 'SCHEDULED' && (
                            <button className="btn btn-primary btn-sm" onClick={() => handleEnroll(s.id)}>
                              {s.availableSeats > 0 ? 'Enroll' : 'Waitlist'}
                            </button>
                          )}
                          {isInstructor && s.status === 'SCHEDULED' && (
                            <>
                              <button className="btn btn-secondary btn-sm" title="Generate QR Code"
                                onClick={() => handleGenerateCode(s.id)}>🔑 Code</button>
                              <button className="btn btn-primary btn-sm" onClick={() => openAttendance(s)}>✅ Att.</button>
                              <button className="btn btn-danger btn-sm" onClick={() => handleCancel(s.id)}>Cancel</button>
                            </>
                          )}
                          {isInstructor && s.status === 'IN_PROGRESS' && (
                            <>
                              <button className="btn btn-primary btn-sm" onClick={() => openAttendance(s)}>✅ Att.</button>
                              <button className="btn btn-success btn-sm" onClick={() => handleComplete(s.id)}>Complete</button>
                            </>
                          )}
                          {isInstructor && s.status === 'COMPLETED' && (
                            <>
                              <button className="btn btn-secondary btn-sm" onClick={() => openSurveys(s)}>📊 Survey</button>
                              {!s.surveySent && (
                                <button className="btn btn-primary btn-sm" onClick={() => handleSendSurvey(s.id)}>Send Survey</button>
                              )}
                            </>
                          )}
                        </div>
                        {s.attendanceCode && s.status === 'SCHEDULED' && (
                          <div style={{ marginTop: 4, fontSize: 11, color: 'var(--primary)', fontWeight: 700 }}>
                            Code: {s.attendanceCode}
                          </div>
                        )}
                        {s.agenda && (
                          <details style={{ marginTop: 4, fontSize: 11 }}>
                            <summary style={{ cursor: 'pointer', color: 'var(--text-muted)' }}>Agenda</summary>
                            <pre style={{ whiteSpace: 'pre-wrap', margin: '4px 0', fontSize: 11 }}>{s.agenda}</pre>
                          </details>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* ── TAB: Templates (US08 AC1) ── */}
      {tab === 'templates' && (
        <div>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
            <h2 style={{ margin: 0, fontSize: 18 }}>Reusable Session Templates</h2>
            {isInstructor && (
              <button className="btn btn-primary" onClick={openNewTpl}>+ New Template</button>
            )}
          </div>
          {templates.length === 0 ? (
            <div className="card">
              <div className="empty-state">
                <div className="empty-icon">📋</div>
                <div className="empty-title">No templates yet</div>
                <div className="empty-desc">Create reusable templates with agenda and materials</div>
              </div>
            </div>
          ) : (
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill,minmax(320px,1fr))', gap: 16 }}>
              {templates.map(t => (
                <div key={t.id} className="card">
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
                    <div>
                      <h3 style={{ margin: '0 0 4px' }}>{t.name}</h3>
                      {t.description && <p style={{ margin: '0 0 8px', color: 'var(--text-muted)', fontSize: 13 }}>{t.description}</p>}
                    </div>
                    {isInstructor && (
                      <div style={{ display: 'flex', gap: 6 }}>
                        <button className="btn btn-secondary btn-sm" onClick={() => openEditTpl(t)}>Edit</button>
                        <button className="btn btn-danger btn-sm" onClick={() => deleteTpl(t.id)}>✕</button>
                      </div>
                    )}
                  </div>
                  <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginBottom: 10 }}>
                    {t.defaultCapacity && <span className="badge badge-secondary">Cap: {t.defaultCapacity}</span>}
                    {t.defaultDurationHours && <span className="badge badge-secondary">{t.defaultDurationHours}h</span>}
                    {t.virtual && <span className="badge badge-primary">🌐 Virtual</span>}
                    {t.defaultLocation && <span className="badge badge-secondary">📍 {t.defaultLocation}</span>}
                  </div>
                  {t.agenda && (
                    <details style={{ marginBottom: 8 }}>
                      <summary style={{ cursor: 'pointer', fontWeight: 600, fontSize: 13 }}>📄 Agenda</summary>
                      <pre style={{ whiteSpace: 'pre-wrap', marginTop: 6, fontSize: 12, color: 'var(--text-muted)', background: 'var(--bg)', padding: 8, borderRadius: 6 }}>{t.agenda}</pre>
                    </details>
                  )}
                  {t.materials && (
                    <details>
                      <summary style={{ cursor: 'pointer', fontWeight: 600, fontSize: 13 }}>📦 Materials</summary>
                      <pre style={{ whiteSpace: 'pre-wrap', marginTop: 6, fontSize: 12, color: 'var(--text-muted)', background: 'var(--bg)', padding: 8, borderRadius: 6 }}>{t.materials}</pre>
                    </details>
                  )}
                  <div style={{ marginTop: 10, fontSize: 11, color: 'var(--text-muted)' }}>
                    Created by {t.createdBy || 'System'} · {new Date(t.createdAt).toLocaleDateString()}
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {/* ── TAB: Attendance (US08 AC2) ── */}
      {tab === 'attendance' && (
        <div>
          {!selectedSessionForAtt ? (
            <div className="card">
              <div className="empty-state">
                <div className="empty-icon">✅</div>
                <div className="empty-title">No session selected</div>
                <div className="empty-desc">Click the "Att." button on a session to manage attendance</div>
              </div>
            </div>
          ) : (
            <>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
                <div>
                  <h2 style={{ margin: 0 }}>{selectedSessionForAtt.courseTitle}</h2>
                  <div style={{ color: 'var(--text-muted)', fontSize: 13, marginTop: 4 }}>
                    {fmtDT(selectedSessionForAtt.startDate)} — Code: {' '}
                    <strong style={{ color: 'var(--primary)' }}>
                      {selectedSessionForAtt.attendanceCode || 'none generated'}
                    </strong>
                  </div>
                </div>
                {isInstructor && !selectedSessionForAtt.attendanceCode && (
                  <button className="btn btn-primary" onClick={() => handleGenerateCode(selectedSessionForAtt.id)}>
                    🔑 Generate Attendance Code
                  </button>
                )}
              </div>

              {/* Self check-in panel */}
              <div className="card" style={{ marginBottom: 16, padding: 16 }}>
                <h4 style={{ margin: '0 0 12px' }}>Self Check-In (via code)</h4>
                <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
                  <input className="form-control" placeholder="Your User ID"
                    value={checkInUserId} onChange={e => setCheckInUserId(e.target.value)}
                    style={{ width: 140 }} />
                  <input className="form-control" placeholder="Attendance Code"
                    value={checkInCode} onChange={e => setCheckInCode(e.target.value.toUpperCase())}
                    style={{ width: 160, textTransform: 'uppercase', letterSpacing: 2, fontWeight: 700 }} />
                  <button className="btn btn-success" onClick={handleSelfCheckIn}>Check In</button>
                </div>
              </div>

              {/* Attendance roster */}
              {attLoading ? (
                <div className="loading-container"><div className="spinner"></div></div>
              ) : attendance.length === 0 ? (
                <div className="card">
                  <div className="empty-state">
                    <div className="empty-icon">👥</div>
                    <div className="empty-title">No attendance records yet</div>
                    <div className="empty-desc">Records appear as learners check in or are marked manually</div>
                  </div>
                </div>
              ) : (
                <div className="card" style={{ padding: 0 }}>
                  <div className="table-wrapper">
                    <table>
                      <thead>
                        <tr>
                          <th>Learner</th>
                          <th>Email</th>
                          <th>Status</th>
                          <th>Checked In</th>
                          <th>Via Code</th>
                          <th>Notes</th>
                          {isInstructor && <th>Update</th>}
                        </tr>
                      </thead>
                      <tbody>
                        {attendance.map(a => (
                          <tr key={a.id}>
                            <td><strong>{a.userName}</strong></td>
                            <td>{a.userEmail}</td>
                            <td><span className={`badge ${attBadge[a.status]}`}>{a.status}</span></td>
                            <td>{a.checkedInAt ? fmtDT(a.checkedInAt) : '—'}</td>
                            <td>{a.qrCodeUsed ? <span style={{ color: 'var(--success)' }}>✓</span> : '—'}</td>
                            <td style={{ fontSize: 12, color: 'var(--text-muted)' }}>{a.notes || '—'}</td>
                            {isInstructor && (
                              <td>
                                <div style={{ display: 'flex', gap: 4 }}>
                                  {(['PRESENT', 'LATE', 'NO_SHOW', 'EXCUSED'] as AttendanceStatus[]).map(st => (
                                    <button key={st}
                                      className={`btn btn-sm ${a.status === st ? 'btn-primary' : 'btn-secondary'}`}
                                      style={{ fontSize: 10, padding: '2px 6px' }}
                                      onClick={() => handleMarkAttendance(a.userId, st)}>
                                      {st}
                                    </button>
                                  ))}
                                </div>
                              </td>
                            )}
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}
            </>
          )}
        </div>
      )}

      {/* ── TAB: Surveys (US08 AC3) ── */}
      {tab === 'surveys' && (
        <div>
          {!selectedSessionForSurvey ? (
            <div className="card">
              <div className="empty-state">
                <div className="empty-icon">⭐</div>
                <div className="empty-title">No session selected</div>
                <div className="empty-desc">Click "📊 Survey" on a completed session to view results</div>
              </div>
            </div>
          ) : surveyLoading ? (
            <div className="loading-container"><div className="spinner"></div></div>
          ) : !surveyResult ? null : (
            <>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 20 }}>
                <div>
                  <h2 style={{ margin: 0 }}>Survey Results — {surveyResult.sessionTitle}</h2>
                  <div style={{ color: 'var(--text-muted)', fontSize: 13, marginTop: 4 }}>
                    {surveyResult.responseCount} response{surveyResult.responseCount !== 1 ? 's' : ''} collected
                  </div>
                </div>
                {isInstructor && !selectedSessionForSurvey.surveySent && (
                  <button className="btn btn-primary" onClick={() => handleSendSurvey(selectedSessionForSurvey.id)}>
                    📧 Send Surveys
                  </button>
                )}
              </div>

              {surveyResult.responseCount === 0 ? (
                <div className="card">
                  <div className="empty-state">
                    <div className="empty-icon">📭</div>
                    <div className="empty-title">No responses yet</div>
                    <div className="empty-desc">
                      {selectedSessionForSurvey.surveySent
                        ? 'Surveys have been sent — awaiting responses'
                        : 'Send surveys to attendees to collect feedback'}
                    </div>
                    {!selectedSessionForSurvey.surveySent && isInstructor && (
                      <button className="btn btn-primary" style={{ marginTop: 12 }}
                        onClick={() => handleSendSurvey(selectedSessionForSurvey.id)}>
                        📧 Send Surveys Now
                      </button>
                    )}
                  </div>
                </div>
              ) : (
                <>
                  {/* Rating cards */}
                  <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill,minmax(200px,1fr))', gap: 16, marginBottom: 20 }}>
                    {[
                      { label: 'Overall', val: surveyResult.avgOverallRating },
                      { label: 'Content Quality', val: surveyResult.avgContentRating },
                      { label: 'Instructor', val: surveyResult.avgInstructorRating },
                      { label: 'Pacing', val: surveyResult.avgPaceRating },
                    ].map(({ label, val }) => (
                      <div key={label} className="card" style={{ textAlign: 'center' }}>
                        <div style={{ fontSize: 13, color: 'var(--text-muted)', marginBottom: 6 }}>{label}</div>
                        <div style={{ fontSize: 28, fontWeight: 800, color: 'var(--primary)' }}>
                          {val > 0 ? val.toFixed(1) : '—'}
                        </div>
                        <div style={{ fontSize: 18, color: '#f59e0b', letterSpacing: 2 }}>
                          {val > 0 ? stars(val) : ''}
                        </div>
                      </div>
                    ))}
                    <div className="card" style={{ textAlign: 'center' }}>
                      <div style={{ fontSize: 13, color: 'var(--text-muted)', marginBottom: 6 }}>Would Recommend</div>
                      <div style={{ fontSize: 28, fontWeight: 800, color: 'var(--success)' }}>
                        {surveyResult.wouldRecommendCount}/{surveyResult.responseCount}
                      </div>
                      <div style={{ fontSize: 13, color: 'var(--text-muted)' }}>
                        {Math.round((surveyResult.wouldRecommendCount / surveyResult.responseCount) * 100)}%
                      </div>
                    </div>
                  </div>

                  {/* Open feedback */}
                  {surveyResult.openFeedbacks.length > 0 && (
                    <div className="card">
                      <h3 style={{ marginTop: 0 }}>Open Feedback</h3>
                      <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                        {surveyResult.openFeedbacks.map((fb, i) => (
                          <div key={i} style={{
                            background: 'var(--bg)', borderRadius: 8, padding: '10px 14px',
                            borderLeft: '3px solid var(--primary)', fontSize: 14
                          }}>
                            "{fb}"
                          </div>
                        ))}
                      </div>
                    </div>
                  )}
                </>
              )}
            </>
          )}
        </div>
      )}

      {/* ── Modal: Create Session ── */}
      {showCreateModal && (
        <div className="modal-overlay" onClick={() => setShowCreateModal(false)}>
          <div className="modal" onClick={e => e.stopPropagation()} style={{ maxWidth: 600, width: '95%' }}>
            <div className="modal-header">
              <h2 className="modal-title">Create New Session</h2>
              <button className="modal-close" onClick={() => setShowCreateModal(false)}>✕</button>
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
                <div>
                  <label className="form-label">Course ID *</label>
                  <input className="form-control" type="number" value={sessionForm.courseId}
                    onChange={e => setSessionForm(f => ({ ...f, courseId: e.target.value }))} />
                </div>
                <div>
                  <label className="form-label">Instructor ID</label>
                  <input className="form-control" type="number" value={sessionForm.instructorId}
                    onChange={e => setSessionForm(f => ({ ...f, instructorId: e.target.value }))} />
                </div>
              </div>

              {/* US08 AC1: template picker */}
              <div>
                <label className="form-label">📋 Use Template (optional)</label>
                <select className="form-control" value={sessionForm.templateId}
                  onChange={e => handleTemplateChange(e.target.value)}>
                  <option value="">— None —</option>
                  {templates.map(t => <option key={t.id} value={t.id}>{t.name}</option>)}
                </select>
              </div>

              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
                <div>
                  <label className="form-label">Start Date/Time *</label>
                  <input className="form-control" type="datetime-local" value={sessionForm.startDate}
                    onChange={e => setSessionForm(f => ({ ...f, startDate: e.target.value }))} />
                </div>
                <div>
                  <label className="form-label">End Date/Time *</label>
                  <input className="form-control" type="datetime-local" value={sessionForm.endDate}
                    onChange={e => setSessionForm(f => ({ ...f, endDate: e.target.value }))} />
                </div>
              </div>

              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
                <div>
                  <label className="form-label">Capacity *</label>
                  <input className="form-control" type="number" value={sessionForm.capacity}
                    onChange={e => setSessionForm(f => ({ ...f, capacity: Number(e.target.value) }))} />
                </div>
                <div>
                  <label className="form-label">Location</label>
                  <input className="form-control" value={sessionForm.location}
                    onChange={e => setSessionForm(f => ({ ...f, location: e.target.value }))} />
                </div>
              </div>

              <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                <input type="checkbox" id="virtual" checked={sessionForm.virtual}
                  onChange={e => setSessionForm(f => ({ ...f, virtual: e.target.checked }))} />
                <label htmlFor="virtual">Virtual Session</label>
                {sessionForm.virtual && (
                  <input className="form-control" placeholder="Meeting link" value={sessionForm.virtualLink}
                    onChange={e => setSessionForm(f => ({ ...f, virtualLink: e.target.value }))}
                    style={{ flex: 1 }} />
                )}
              </div>

              {/* US08 AC1: agenda & materials */}
              <div>
                <label className="form-label">📄 Agenda</label>
                <textarea className="form-control" rows={4} value={sessionForm.agenda}
                  placeholder="Session agenda (pre-filled from template if selected)"
                  onChange={e => setSessionForm(f => ({ ...f, agenda: e.target.value }))} />
              </div>
              <div>
                <label className="form-label">📦 Materials</label>
                <textarea className="form-control" rows={3} value={sessionForm.materials}
                  placeholder="Required materials / resources"
                  onChange={e => setSessionForm(f => ({ ...f, materials: e.target.value }))} />
              </div>

              <div>
                <label className="form-label">Notes</label>
                <textarea className="form-control" rows={2} value={sessionForm.notes}
                  onChange={e => setSessionForm(f => ({ ...f, notes: e.target.value }))} />
              </div>
            </div>
            <div style={{ display: 'flex', gap: 10, marginTop: 20, justifyContent: 'flex-end' }}>
              <button className="btn btn-secondary" onClick={() => setShowCreateModal(false)}>Cancel</button>
              <button className="btn btn-primary" onClick={handleCreateSession}>Create Session</button>
            </div>
          </div>
        </div>
      )}

      {/* ── Modal: Template Form ── */}
      {showTplModal && (
        <div className="modal-overlay" onClick={() => setShowTplModal(false)}>
          <div className="modal" onClick={e => e.stopPropagation()} style={{ maxWidth: 600, width: '95%' }}>
            <div className="modal-header">
              <h2 className="modal-title">{editTpl ? 'Edit' : 'New'} Session Template</h2>
              <button className="modal-close" onClick={() => setShowTplModal(false)}>✕</button>
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
              <div>
                <label className="form-label">Template Name *</label>
                <input className="form-control" value={tplForm.name}
                  onChange={e => setTplForm(f => ({ ...f, name: e.target.value }))} />
              </div>
              <div>
                <label className="form-label">Description</label>
                <input className="form-control" value={tplForm.description}
                  onChange={e => setTplForm(f => ({ ...f, description: e.target.value }))} />
              </div>
              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 12 }}>
                <div>
                  <label className="form-label">Default Capacity</label>
                  <input className="form-control" type="number" value={tplForm.defaultCapacity}
                    onChange={e => setTplForm(f => ({ ...f, defaultCapacity: Number(e.target.value) }))} />
                </div>
                <div>
                  <label className="form-label">Duration (hrs)</label>
                  <input className="form-control" type="number" value={tplForm.defaultDurationHours}
                    onChange={e => setTplForm(f => ({ ...f, defaultDurationHours: Number(e.target.value) }))} />
                </div>
                <div style={{ display: 'flex', flexDirection: 'column', justifyContent: 'flex-end' }}>
                  <label style={{ display: 'flex', alignItems: 'center', gap: 8, cursor: 'pointer' }}>
                    <input type="checkbox" checked={tplForm.virtual}
                      onChange={e => setTplForm(f => ({ ...f, virtual: e.target.checked }))} />
                    Virtual
                  </label>
                </div>
              </div>
              <div>
                <label className="form-label">Default Location</label>
                <input className="form-control" value={tplForm.defaultLocation}
                  onChange={e => setTplForm(f => ({ ...f, defaultLocation: e.target.value }))} />
              </div>
              <div>
                <label className="form-label">📄 Default Agenda</label>
                <textarea className="form-control" rows={5} value={tplForm.agenda}
                  placeholder="e.g.&#10;09:00 - Introduction&#10;09:30 - Topic 1&#10;11:00 - Break&#10;11:15 - Topic 2&#10;12:30 - Q&A"
                  onChange={e => setTplForm(f => ({ ...f, agenda: e.target.value }))} />
              </div>
              <div>
                <label className="form-label">📦 Default Materials</label>
                <textarea className="form-control" rows={4} value={tplForm.materials}
                  placeholder="e.g.&#10;- Workbook (PDF)&#10;- Slides deck&#10;- Lab environment access"
                  onChange={e => setTplForm(f => ({ ...f, materials: e.target.value }))} />
              </div>
              <div>
                <label className="form-label">Notes</label>
                <textarea className="form-control" rows={2} value={tplForm.notes}
                  onChange={e => setTplForm(f => ({ ...f, notes: e.target.value }))} />
              </div>
            </div>
            <div style={{ display: 'flex', gap: 10, marginTop: 20, justifyContent: 'flex-end' }}>
              <button className="btn btn-secondary" onClick={() => setShowTplModal(false)}>Cancel</button>
              <button className="btn btn-primary" onClick={saveTpl}>
                {editTpl ? 'Update Template' : 'Create Template'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default Sessions;
