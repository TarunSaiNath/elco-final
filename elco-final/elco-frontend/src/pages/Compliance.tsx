import React, { useEffect, useMemo, useState } from 'react';
import { complianceApi } from '../api/complianceApi';
import { courseApi } from '../api/courseApi';
import { useAuth } from '../context/AuthContext';
import {
  ComplianceRecord,
  ComplianceRecurrence,
  ComplianceStatusValue,
  Course,
  MandatoryAssignment,
  NonComplianceSummary,
} from '../types';

const statusColor: Record<ComplianceStatusValue, string> = {
  COMPLIANT: 'var(--success)',
  NON_COMPLIANT: 'var(--danger)',
  PENDING: 'var(--warning)',
  WAIVED: 'var(--gray-500)',
};

const fmtDate = (value?: string) =>
  value ? new Date(value).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' }) : '-';

const pct = (value: number) => `${(value || 0).toFixed(1)}%`;

const RateBar: React.FC<{ value: number; color?: string }> = ({ value, color = 'var(--primary)' }) => (
  <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
    <div className="progress-bar" style={{ width: 100, flexShrink: 0 }}>
      <div className="progress-fill" style={{ width: `${Math.min(100, Math.max(0, value || 0))}%`, background: color }} />
    </div>
    <span style={{ fontSize: 12, fontWeight: 600 }}>{pct(value)}</span>
  </div>
);

const StatusBadge: React.FC<{ status: ComplianceStatusValue }> = ({ status }) => (
  <span
    style={{
      color: statusColor[status],
      background: 'var(--gray-50)',
      border: `1px solid ${statusColor[status]}`,
      borderRadius: 999,
      padding: '3px 8px',
      fontSize: 11,
      fontWeight: 700,
      whiteSpace: 'nowrap',
    }}
  >
    {status.replace('_', ' ')}
  </span>
);

const Compliance: React.FC = () => {
  const { user } = useAuth();
  const isAdminLike = user?.roles.some(r => r === 'ROLE_ADMIN' || r === 'ROLE_COMPLIANCE') ?? false;
  const isManager = user?.roles.includes('ROLE_MANAGER') ?? false;

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [assignments, setAssignments] = useState<MandatoryAssignment[]>([]);
  const [summary, setSummary] = useState<NonComplianceSummary | null>(null);
  const [records, setRecords] = useState<ComplianceRecord[]>([]);
  const [teamRecords, setTeamRecords] = useState<ComplianceRecord[]>([]);
  const [courses, setCourses] = useState<Course[]>([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [orgFilter, setOrgFilter] = useState('');
  const [showCreate, setShowCreate] = useState(false);
  const [saving, setSaving] = useState(false);

  const [courseId, setCourseId] = useState('');
  const [targetOrgUnit, setTargetOrgUnit] = useState('');
  const [targetRole, setTargetRole] = useState('');
  const [targetLocation, setTargetLocation] = useState('');
  const [recurrence, setRecurrence] = useState<ComplianceRecurrence>('ANNUAL');
  const [recurrenceAnchor, setRecurrenceAnchor] = useState(new Date().toISOString().slice(0, 10));
  const [gracePeriodDays, setGracePeriodDays] = useState(14);
  const [notes, setNotes] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      if (isAdminLike) {
        const [assignmentRes, dashboardRes, recordRes, courseRes] = await Promise.all([
          complianceApi.getAssignments(),
          complianceApi.getDashboard(),
          complianceApi.getRecords({ status: statusFilter || undefined, orgUnit: orgFilter || undefined, page: 0, size: 100 }),
          courseApi.getMandatory(),
        ]);
        if (assignmentRes.success) setAssignments(assignmentRes.data);
        if (dashboardRes.success) setSummary(dashboardRes.data);
        if (recordRes.success) setRecords(recordRes.data.content ?? []);
        if (courseRes.success) setCourses(courseRes.data);
      } else if (isManager) {
        const teamRes = await complianceApi.getMyTeam(statusFilter || undefined);
        if (teamRes.success) setTeamRecords(teamRes.data);
      } else {
        const myRes = await complianceApi.getMyCompliance();
        if (myRes.success) setTeamRecords(myRes.data);
      }
    } catch {
      setError('Failed to load compliance data');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [statusFilter, orgFilter, isAdminLike, isManager]);

  const orgOptions = useMemo(() => {
    const orgs = new Set<string>();
    summary?.byOrgUnit?.forEach(o => o.orgUnit && orgs.add(o.orgUnit));
    records.forEach(r => r.orgUnit && orgs.add(r.orgUnit));
    return Array.from(orgs).sort();
  }, [records, summary]);

  const resetForm = () => {
    setCourseId('');
    setTargetOrgUnit('');
    setTargetRole('');
    setTargetLocation('');
    setRecurrence('ANNUAL');
    setRecurrenceAnchor(new Date().toISOString().slice(0, 10));
    setGracePeriodDays(14);
    setNotes('');
  };

  const createAssignment = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!courseId) return;
    setSaving(true);
    setError('');
    try {
      const res = await complianceApi.createAssignment({
        courseId: Number(courseId),
        targetOrgUnit: targetOrgUnit || undefined,
        targetRole: targetRole || undefined,
        targetLocation: targetLocation || undefined,
        recurrence,
        recurrenceAnchor: recurrenceAnchor || undefined,
        gracePeriodDays,
        notes: notes || undefined,
      });
      if (res.success) {
        resetForm();
        setShowCreate(false);
        await load();
      } else {
        setError(res.error || 'Could not create assignment');
      }
    } catch (err: any) {
      setError(err.response?.data?.error || 'Could not create assignment');
    } finally {
      setSaving(false);
    }
  };

  const waive = async (record: ComplianceRecord) => {
    const note = window.prompt('Waiver note', 'Approved exception');
    if (!note) return;
    await complianceApi.waive(record.id, note);
    await load();
  };

  const exportLog = async () => {
    await complianceApi.exportCompletionLog(orgFilter || undefined);
  };

  const visibleRecords = isAdminLike ? records : teamRecords;

  if (loading) return <div className="loading-container"><div className="spinner"></div></div>;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Compliance</h1>
          <p className="page-subtitle">Mandatory training recurrence, grace windows, and audit records</p>
        </div>
        {isAdminLike && (
          <div style={{ display: 'flex', gap: 10 }}>
            <button className="btn btn-secondary" onClick={exportLog}>Export Signed Log</button>
            <button className="btn btn-primary" onClick={() => setShowCreate(v => !v)}>
              {showCreate ? 'Close' : 'New Assignment'}
            </button>
          </div>
        )}
      </div>

      {error && <div className="alert alert-danger" style={{ marginBottom: 18 }}>{error}</div>}

      {isAdminLike && summary && (
        <>
          <div className="stats-grid stats-grid-4" style={{ marginBottom: 22 }}>
            {[
              { label: 'Users in Scope', value: summary.totalUsersInScope, color: 'blue' },
              { label: 'Compliant', value: summary.compliantCount, color: 'green' },
              { label: 'Non-Compliant', value: summary.nonCompliantCount, color: 'red' },
              { label: 'Pending', value: summary.pendingCount, color: 'orange' },
            ].map(s => (
              <div key={s.label} className="stat-card">
                <div className={`stat-icon ${s.color}`}>{s.label.slice(0, 1)}</div>
                <div><div className="stat-value">{s.value.toLocaleString()}</div><div className="stat-label">{s.label}</div></div>
              </div>
            ))}
          </div>

          <div className="card" style={{ marginBottom: 22 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 20 }}>
              <div>
                <h3 style={{ fontSize: 15, marginBottom: 4 }}>Overall Compliance</h3>
                <div style={{ color: 'var(--gray-500)', fontSize: 12 }}>{summary.totalAssignments} active assignment rules</div>
              </div>
              <div style={{ width: 180 }}><RateBar value={summary.overallComplianceRate} color="var(--success)" /></div>
            </div>
          </div>
        </>
      )}

      {isAdminLike && showCreate && (
        <form className="card" style={{ marginBottom: 22 }} onSubmit={createAssignment}>
          <div className="content-grid content-grid-3">
            <div className="form-group">
              <label className="form-label">Course</label>
              <select className="form-control" value={courseId} onChange={e => setCourseId(e.target.value)} required>
                <option value="">Select mandatory course</option>
                {courses.map(c => <option key={c.id} value={c.id}>{c.title}</option>)}
              </select>
            </div>
            <div className="form-group">
              <label className="form-label">Recurrence</label>
              <select className="form-control" value={recurrence} onChange={e => setRecurrence(e.target.value as ComplianceRecurrence)}>
                <option value="ANNUAL">Annual</option>
                <option value="QUARTERLY">Quarterly</option>
                <option value="NONE">One-time</option>
              </select>
            </div>
            <div className="form-group">
              <label className="form-label">Grace Days</label>
              <input className="form-control" type="number" min={0} value={gracePeriodDays} onChange={e => setGracePeriodDays(Number(e.target.value))} />
            </div>
            <div className="form-group">
              <label className="form-label">Anchor Date</label>
              <input className="form-control" type="date" value={recurrenceAnchor} onChange={e => setRecurrenceAnchor(e.target.value)} />
            </div>
            <div className="form-group">
              <label className="form-label">Org Unit</label>
              <input className="form-control" value={targetOrgUnit} onChange={e => setTargetOrgUnit(e.target.value)} placeholder="All org units" />
            </div>
            <div className="form-group">
              <label className="form-label">Role</label>
              <select className="form-control" value={targetRole} onChange={e => setTargetRole(e.target.value)}>
                <option value="">All roles</option>
                <option value="ROLE_LEARNER">Learner</option>
                <option value="ROLE_MANAGER">Manager</option>
                <option value="ROLE_INSTRUCTOR">Instructor</option>
                <option value="ROLE_ADMIN">Admin</option>
              </select>
            </div>
          </div>
          <div className="form-group" style={{ marginTop: 12 }}>
            <label className="form-label">Location</label>
            <input className="form-control" value={targetLocation} onChange={e => setTargetLocation(e.target.value)} placeholder="All locations" />
          </div>
          <div className="form-group">
            <label className="form-label">Notes</label>
            <input className="form-control" value={notes} onChange={e => setNotes(e.target.value)} />
          </div>
          <button className="btn btn-primary" disabled={saving}>{saving ? 'Saving...' : 'Create Assignment'}</button>
        </form>
      )}

      {isAdminLike && (
        <div className="content-grid content-grid-2" style={{ marginBottom: 22 }}>
          <GroupTable
            title="By Org Unit"
            rows={(summary?.byOrgUnit || []).map(g => ({
              key: g.orgUnit,
              name: g.orgUnit,
              total: g.total,
              compliant: g.compliant,
              nonCompliant: g.nonCompliant,
              pending: g.pending,
              complianceRate: g.complianceRate,
            }))}
          />
          <GroupTable
            title="By Manager"
            rows={(summary?.byManager || []).map(g => ({
              key: String(g.managerId),
              name: g.managerName || 'Unassigned',
              total: g.total,
              compliant: g.compliant,
              nonCompliant: g.nonCompliant,
              pending: g.pending,
              complianceRate: g.complianceRate,
            }))}
          />
        </div>
      )}

      {isAdminLike && assignments.length > 0 && (
        <div className="card" style={{ marginBottom: 22 }}>
          <h3 style={{ fontSize: 15, marginBottom: 14 }}>Mandatory Assignments</h3>
          <div className="table-wrapper">
            <table>
              <thead><tr><th>Course</th><th>Scope</th><th>Recurrence</th><th>Due</th><th>Deadline</th><th>Rate</th></tr></thead>
              <tbody>
                {assignments.map(a => {
                  const rate = a.totalUsersInScope > 0 ? (a.compliantCount * 100) / a.totalUsersInScope : 0;
                  const scope = [a.targetOrgUnit, a.targetRole, a.targetLocation].filter(Boolean).join(' / ') || 'All users';
                  return (
                    <tr key={a.id}>
                      <td><strong>{a.courseTitle}</strong></td>
                      <td>{scope}</td>
                      <td>{a.recurrence}</td>
                      <td>{fmtDate(a.currentCycleDue)}</td>
                      <td>{fmtDate(a.currentCycleDeadline)} <span style={{ color: 'var(--gray-400)' }}>+{a.gracePeriodDays}d</span></td>
                      <td><RateBar value={rate} color="var(--success)" /></td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}

      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', gap: 14, alignItems: 'center', marginBottom: 14 }}>
          <h3 style={{ fontSize: 15 }}>{isAdminLike ? 'Compliance Records' : 'Team Compliance'}</h3>
          <div style={{ display: 'flex', gap: 8 }}>
            <select className="form-control" style={{ width: 170 }} value={statusFilter} onChange={e => setStatusFilter(e.target.value)}>
              <option value="">All statuses</option>
              <option value="NON_COMPLIANT">Non-compliant</option>
              <option value="PENDING">Pending</option>
              <option value="COMPLIANT">Compliant</option>
              <option value="WAIVED">Waived</option>
            </select>
            {isAdminLike && (
              <select className="form-control" style={{ width: 170 }} value={orgFilter} onChange={e => setOrgFilter(e.target.value)}>
                <option value="">All org units</option>
                {orgOptions.map(org => <option key={org} value={org}>{org}</option>)}
              </select>
            )}
          </div>
        </div>
        <div className="table-wrapper">
          <table>
            <thead>
              <tr>
                <th>Learner</th><th>Course</th><th>Org</th><th>Manager</th><th>Status</th><th>Due</th><th>Completed</th><th>Signature</th><th></th>
              </tr>
            </thead>
            <tbody>
              {visibleRecords.length === 0 ? (
                <tr><td colSpan={9} style={{ textAlign: 'center', color: 'var(--gray-400)', padding: 24 }}>No records found</td></tr>
              ) : visibleRecords.map(r => (
                <tr key={r.id}>
                  <td><strong>{r.userName}</strong><div style={{ fontSize: 11, color: 'var(--gray-400)' }}>{r.userEmail}</div></td>
                  <td>{r.courseTitle}<div style={{ fontSize: 11, color: 'var(--gray-400)' }}>{r.recurrence}</div></td>
                  <td>{r.orgUnit || '-'}</td>
                  <td>{r.managerName || '-'}</td>
                  <td><StatusBadge status={r.status} /></td>
                  <td>{fmtDate(r.cycleDue)}<div style={{ fontSize: 11, color: 'var(--gray-400)' }}>{fmtDate(r.cycleDeadline)}</div></td>
                  <td>{fmtDate(r.completedAt)}{r.completionScore != null && <div style={{ fontSize: 11 }}>{r.completionScore}%</div>}</td>
                  <td style={{ fontFamily: 'monospace', fontSize: 11, maxWidth: 160, overflow: 'hidden', textOverflow: 'ellipsis' }}>
                    {r.signatureToken || '-'}
                  </td>
                  <td>
                    {isAdminLike && r.status === 'NON_COMPLIANT' && (
                      <button className="btn btn-secondary btn-sm" onClick={() => waive(r)}>Waive</button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};

type GroupRow = {
  key: string;
  name: string;
  total: number;
  compliant: number;
  nonCompliant: number;
  pending: number;
  complianceRate: number;
};

const GroupTable: React.FC<{ title: string; rows: GroupRow[] }> = ({ title, rows }) => (
  <div className="card">
    <h3 style={{ fontSize: 15, marginBottom: 14 }}>{title}</h3>
    <div className="table-wrapper">
      <table>
        <thead><tr><th>Name</th><th>Total</th><th>Non-Compliant</th><th>Pending</th><th>Rate</th></tr></thead>
        <tbody>
          {rows.length === 0 ? (
            <tr><td colSpan={5} style={{ textAlign: 'center', color: 'var(--gray-400)' }}>No data</td></tr>
          ) : rows.map(r => (
            <tr key={r.key}>
              <td><strong>{r.name}</strong></td>
              <td>{r.total}</td>
              <td style={{ color: r.nonCompliant > 0 ? 'var(--danger)' : 'inherit', fontWeight: 600 }}>{r.nonCompliant}</td>
              <td>{r.pending}</td>
              <td><RateBar value={r.complianceRate} color={r.complianceRate < 80 ? 'var(--warning)' : 'var(--success)'} /></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  </div>
);

export default Compliance;
