import React, { useEffect, useState, useCallback } from 'react';
import { teamSkillsApi } from '../api/teamSkillsApi';
import { useAuth } from '../context/AuthContext';
import {
  TeamSkillsDashboard as TSD,
  ProficiencyLevel,
  FilterOptions,
} from '../types';

// ── Helpers ───────────────────────────────────────────────────────────────────
const PROF_COLORS: Record<string, string> = {
  EXPERT:       '#15803d',
  ADVANCED:     '#2563eb',
  INTERMEDIATE: '#d97706',
  BEGINNER:     '#9ca3af',
  null:         '#f3f4f6',
};
const PROF_BG: Record<string, string> = {
  EXPERT:       '#f0fdf4',
  ADVANCED:     '#eff6ff',
  INTERMEDIATE: '#fffbeb',
  BEGINNER:     '#f9fafb',
  null:         '#f3f4f6',
};
const SEVERITY_COLOR: Record<string, string> = {
  HIGH:   '#dc2626',
  MEDIUM: '#d97706',
  LOW:    '#16a34a',
};
const tenureLabel = (months: number) => {
  if (months < 12) return `${months}mo`;
  return `${(months / 12).toFixed(1)}y`;
};

const ProfCell: React.FC<{ level: ProficiencyLevel | null; required?: ProficiencyLevel | null }> = ({
  level, required
}) => {
  const color = PROF_COLORS[level ?? 'null'];
  const bg    = PROF_BG[level ?? 'null'];
  const short = level ? level.slice(0, 3) : '—';
  const isBelowRequired = level && required &&
    ['BEGINNER','INTERMEDIATE','ADVANCED','EXPERT'].indexOf(level) <
    ['BEGINNER','INTERMEDIATE','ADVANCED','EXPERT'].indexOf(required);
  return (
    <div
      title={level ?? 'Not acquired'}
      style={{
        width: 60, height: 34, display: 'flex', alignItems: 'center', justifyContent: 'center',
        background: level ? bg : '#f9fafb',
        border: `1.5px solid ${isBelowRequired ? '#dc2626' : level ? color + '60' : '#e5e7eb'}`,
        borderRadius: 4, fontSize: 10, fontWeight: 700, color: level ? color : '#9ca3af',
        flexShrink: 0,
      }}>
      {short}
    </div>
  );
};

type Tab = 'heatmap' | 'members' | 'gaps';

// ── Main Component ─────────────────────────────────────────────────────────────
const TeamSkillsDashboardPage: React.FC = () => {
  const { user } = useAuth();
  const isAdmin   = user?.roles.includes('ROLE_ADMIN') ?? false;
  const isManager = (user?.roles.includes('ROLE_MANAGER') || isAdmin) ?? false;

  const [tab, setTab]         = useState<Tab>('heatmap');
  const [loading, setLoading] = useState(true);
  const [data, setData]       = useState<TSD | null>(null);
  const [filterOpts, setFilterOpts] = useState<FilterOptions | null>(null);
  const [error, setError]     = useState('');

  // AC2: active filters
  const [location,   setLocation]   = useState('');
  const [project,    setProject]    = useState('');
  const [tenureBand, setTenureBand] = useState('');

  // UI state
  const [expandedCluster, setExpandedCluster] = useState<number | null>(null);
  const [expandedMember,  setExpandedMember]  = useState<number | null>(null);
  const [heatmapSearch,   setHeatmapSearch]   = useState('');

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const params = {
        location:   location   || undefined,
        project:    project    || undefined,
        tenureBand: tenureBand || undefined,
      };
      const res = await teamSkillsApi.getDashboard(params);
      if (res.success) setData(res.data);
      else setError(res.error || 'Failed to load team skills data');
    } catch (e: any) {
      setError(e.response?.data?.error || 'Failed to load team skills dashboard');
    } finally {
      setLoading(false);
    }
  }, [location, project, tenureBand]);

  useEffect(() => {
    teamSkillsApi.getFilterOptions()
      .then(r => { if (r.success) setFilterOpts(r.data); })
      .catch(() => { /* non-fatal */ });
  }, []);

  useEffect(() => { loadDashboard(); }, [loadDashboard]);

  if (!isManager) {
    return (
      <div className="card" style={{ textAlign: 'center', padding: 40 }}>
        <div style={{ fontSize: 40, marginBottom: 12 }}>🔒</div>
        <h2>Manager Access Required</h2>
        <p style={{ color: 'var(--text-muted)' }}>
          The team skills dashboard is available to managers and administrators only.
        </p>
      </div>
    );
  }

  const filteredHeatmap = (data?.heatmapRows || []).filter(r =>
    !heatmapSearch || r.skillName.toLowerCase().includes(heatmapSearch.toLowerCase()) ||
    (r.skillCategory || '').toLowerCase().includes(heatmapSearch.toLowerCase())
  );

  return (
    <div>
      {/* Header */}
      <div className="page-header">
        <div>
          <h1 className="page-title">Team Skills Dashboard</h1>
          <p className="page-subtitle">
            US10 — Skills heatmap, gap analysis, and learning recommendations for your team
          </p>
        </div>
        <button className="btn btn-secondary" onClick={loadDashboard}>↻ Refresh</button>
      </div>

      {/* AC2: Filters */}
      <div className="card" style={{ marginBottom: 16, padding: '14px 20px' }}>
        <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap', alignItems: 'center' }}>
          <span style={{ fontWeight: 600, fontSize: 13 }}>🔍 Filter Team:</span>

          <select className="form-control" style={{ width: 160 }}
            value={location} onChange={e => setLocation(e.target.value)}>
            <option value="">All Locations</option>
            {(filterOpts?.locations || []).map(l => <option key={l} value={l}>{l}</option>)}
          </select>

          <select className="form-control" style={{ width: 170 }}
            value={project} onChange={e => setProject(e.target.value)}>
            <option value="">All Projects / Org Units</option>
            {(filterOpts?.projects || []).map(p => <option key={p} value={p}>{p}</option>)}
          </select>

          <select className="form-control" style={{ width: 140 }}
            value={tenureBand} onChange={e => setTenureBand(e.target.value)}>
            <option value="">All Tenures</option>
            <option value="&lt;1y">&lt; 1 year</option>
            <option value="1-3y">1 – 3 years</option>
            <option value="3-5y">3 – 5 years</option>
            <option value="5y+">5+ years</option>
          </select>

          {(location || project || tenureBand) && (
            <button className="btn btn-secondary btn-sm"
              onClick={() => { setLocation(''); setProject(''); setTenureBand(''); }}>
              ✕ Clear Filters
            </button>
          )}

          {data && (
            <span style={{ marginLeft: 'auto', fontSize: 13, color: 'var(--text-muted)' }}>
              Showing <strong>{data.teamSize}</strong> member{data.teamSize !== 1 ? 's' : ''}
              {(location || project || tenureBand) && ' (filtered)'}
            </span>
          )}
        </div>
      </div>

      {loading ? (
        <div className="loading-container"><div className="spinner"></div></div>
      ) : error ? (
        <div className="alert alert-danger">
          {error}
          <button className="btn btn-secondary btn-sm" style={{ marginLeft: 12 }}
            onClick={loadDashboard}>Retry</button>
        </div>
      ) : !data || data.teamSize === 0 ? (
        <div className="card"><div className="empty-state">
          <div className="empty-icon">👥</div>
          <div className="empty-title">No team members found</div>
          <div className="empty-desc">
            {location || project || tenureBand
              ? 'Try adjusting your filters'
              : 'No direct reports found for your account'}
          </div>
        </div></div>
      ) : (
        <>
          {/* Summary KPI cards */}
          <div style={{
            display: 'grid', gridTemplateColumns: 'repeat(auto-fill,minmax(160px,1fr))',
            gap: 14, marginBottom: 20
          }}>
            {[
              { icon: '👥', label: 'Team Size',         value: data.teamSize,                            color: '#3b82f6' },
              { icon: '📈', label: 'Skill Readiness',   value: `${data.overallSkillReadinessPercent}%`,  color: data.overallSkillReadinessPercent >= 70 ? '#16a34a' : '#d97706' },
              { icon: '❌', label: 'Total Skill Gaps',  value: data.totalSkillGaps,                       color: '#dc2626' },
              { icon: '⚠️', label: 'Critical Gaps (>3)', value: data.membersWithCriticalGaps,             color: '#d97706' },
              { icon: '🎯', label: 'Gap Clusters',      value: data.gapClusters.length,                   color: '#7c3aed' },
            ].map(s => (
              <div key={s.label} className="card" style={{ textAlign: 'center' }}>
                <div style={{ fontSize: 24, marginBottom: 4 }}>{s.icon}</div>
                <div style={{ fontSize: 24, fontWeight: 800, color: s.color }}>{s.value}</div>
                <div style={{ fontSize: 11, color: 'var(--text-muted)', marginTop: 2 }}>{s.label}</div>
              </div>
            ))}
          </div>

          {/* Tabs */}
          <div style={{
            display: 'flex', gap: 4, marginBottom: 20,
            borderBottom: '2px solid var(--border)'
          }}>
            {([
              { key: 'heatmap', label: `🗺️ Skills Heatmap (${data.heatmapRows.length} skills)` },
              { key: 'members', label: `👤 Member Drill-Down (${data.memberSummaries.length})` },
              { key: 'gaps',    label: `🎯 Gap Clusters & Learning (${data.gapClusters.length})` },
            ] as { key: Tab; label: string }[]).map(t => (
              <button key={t.key} onClick={() => setTab(t.key)} style={{
                padding: '8px 18px', background: 'none', border: 'none', cursor: 'pointer',
                fontWeight: tab === t.key ? 700 : 400,
                color: tab === t.key ? 'var(--primary)' : 'var(--text-muted)',
                borderBottom: tab === t.key ? '2px solid var(--primary)' : '2px solid transparent',
                marginBottom: -2, fontSize: 14,
              }}>{t.label}</button>
            ))}
          </div>

          {/* ══ TAB: Skills Heatmap (AC1) ══ */}
          {tab === 'heatmap' && (
            <div>
              {/* Legend + search */}
              <div style={{
                display: 'flex', justifyContent: 'space-between',
                alignItems: 'center', marginBottom: 14, flexWrap: 'wrap', gap: 10
              }}>
                <div style={{ display: 'flex', gap: 12, alignItems: 'center', flexWrap: 'wrap' }}>
                  {[
                    { label: 'Expert',       color: '#15803d', bg: '#f0fdf4' },
                    { label: 'Advanced',     color: '#2563eb', bg: '#eff6ff' },
                    { label: 'Intermediate', color: '#d97706', bg: '#fffbeb' },
                    { label: 'Beginner',     color: '#9ca3af', bg: '#f9fafb' },
                    { label: 'Not acquired', color: '#e5e7eb', bg: '#f9fafb' },
                  ].map(l => (
                    <div key={l.label} style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
                      <div style={{ width: 14, height: 14, borderRadius: 3, background: l.bg, border: `1.5px solid ${l.color}` }} />
                      <span style={{ fontSize: 11, color: 'var(--text-muted)' }}>{l.label}</span>
                    </div>
                  ))}
                  <div style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
                    <div style={{ width: 14, height: 14, borderRadius: 3, background: '#fff', border: '1.5px solid #dc2626' }} />
                    <span style={{ fontSize: 11, color: '#dc2626' }}>Below required</span>
                  </div>
                </div>
                <input
                  className="form-control" placeholder="Search skills..." style={{ width: 200 }}
                  value={heatmapSearch} onChange={e => setHeatmapSearch(e.target.value)}
                />
              </div>

              {filteredHeatmap.length === 0 ? (
                <div className="card"><div className="empty-state">
                  <div className="empty-icon">🔍</div>
                  <div className="empty-title">No skills match "{heatmapSearch}"</div>
                </div></div>
              ) : (
                <div style={{ overflowX: 'auto' }}>
                  <table style={{ borderCollapse: 'collapse', width: '100%', minWidth: 600 }}>
                    <thead>
                      <tr style={{ background: '#f8fafc' }}>
                        <th style={{
                          padding: '10px 14px', textAlign: 'left', fontSize: 12,
                          fontWeight: 700, border: '1px solid #e5e7eb',
                          position: 'sticky', left: 0, background: '#f8fafc', zIndex: 2, minWidth: 180
                        }}>
                          Skill
                        </th>
                        <th style={{
                          padding: '10px 8px', textAlign: 'center', fontSize: 11,
                          fontWeight: 700, border: '1px solid #e5e7eb', color: '#6b7280', minWidth: 60
                        }}>
                          Required
                        </th>
                        {data.memberHeaders.map(h => (
                          <th key={h.userId} style={{
                            padding: '6px 4px', textAlign: 'center', fontSize: 10,
                            border: '1px solid #e5e7eb', minWidth: 68, maxWidth: 80
                          }}>
                            <div style={{ fontWeight: 700, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis', maxWidth: 68 }}
                              title={h.fullName}>
                              {h.fullName.split(' ')[0]}
                            </div>
                            <div style={{ color: '#9ca3af', fontSize: 9 }}>{tenureLabel(h.tenureMonths)}</div>
                          </th>
                        ))}
                        <th style={{ padding: '10px 8px', textAlign: 'center', fontSize: 11, border: '1px solid #e5e7eb', minWidth: 60 }}>
                          Gap %
                        </th>
                      </tr>
                    </thead>
                    <tbody>
                      {filteredHeatmap.map((row, ri) => {
                        const totalMembers = data.memberHeaders.length;
                        const gapPct = totalMembers > 0
                          ? Math.round(((row.missingCount + row.belowRequiredCount) / totalMembers) * 100)
                          : 0;
                        return (
                          <tr key={row.skillId}
                            style={{ background: ri % 2 === 0 ? '#fff' : '#fafafa' }}>
                            <td style={{
                              padding: '6px 14px', fontSize: 12, border: '1px solid #f0f0f0',
                              position: 'sticky', left: 0, background: ri % 2 === 0 ? '#fff' : '#fafafa',
                              zIndex: 1
                            }}>
                              <div style={{ fontWeight: 600 }}>{row.skillName}</div>
                              {row.skillCategory && (
                                <div style={{ fontSize: 10, color: '#9ca3af' }}>{row.skillCategory}</div>
                              )}
                            </td>
                            <td style={{ padding: '4px', textAlign: 'center', border: '1px solid #f0f0f0' }}>
                              {row.requiredLevel ? (
                                <span style={{
                                  fontSize: 9, fontWeight: 700, padding: '2px 5px', borderRadius: 3,
                                  background: PROF_BG[row.requiredLevel], color: PROF_COLORS[row.requiredLevel],
                                  border: `1px solid ${PROF_COLORS[row.requiredLevel]}60`
                                }}>
                                  {row.requiredLevel.slice(0, 3)}
                                </span>
                              ) : <span style={{ color: '#d1d5db', fontSize: 10 }}>—</span>}
                            </td>
                            {row.proficiencies.map((prof, mi) => (
                              <td key={mi} style={{ padding: '4px 4px', textAlign: 'center', border: '1px solid #f0f0f0' }}>
                                <div style={{ display: 'flex', justifyContent: 'center' }}>
                                  <ProfCell level={prof} required={row.requiredLevel} />
                                </div>
                              </td>
                            ))}
                            <td style={{ padding: '4px 8px', textAlign: 'center', border: '1px solid #f0f0f0' }}>
                              <div style={{
                                fontSize: 11, fontWeight: 700,
                                color: gapPct > 50 ? '#dc2626' : gapPct > 25 ? '#d97706' : '#16a34a'
                              }}>
                                {gapPct}%
                              </div>
                              <div style={{ fontSize: 9, color: '#9ca3af' }}>
                                {row.missingCount}↓ {row.belowRequiredCount}⚠
                              </div>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}

              <div style={{ marginTop: 10, fontSize: 11, color: 'var(--text-muted)' }}>
                ↓ = missing skill entirely · ⚠ = below required level · Red border = below requirement
              </div>
            </div>
          )}

          {/* ══ TAB: Member Drill-Down (AC1 + AC2) ══ */}
          {tab === 'members' && (
            <div>
              {data.memberSummaries.map(m => (
                <div key={m.userId} className="card" style={{ marginBottom: 12 }}>
                  <div style={{
                    display: 'flex', justifyContent: 'space-between',
                    alignItems: 'flex-start', cursor: 'pointer'
                  }}
                    onClick={() => setExpandedMember(expandedMember === m.userId ? null : m.userId)}>
                    <div>
                      <div style={{ fontWeight: 700, fontSize: 15 }}>{m.fullName}</div>
                      <div style={{ fontSize: 12, color: 'var(--text-muted)', marginTop: 3 }}>
                        {m.jobTitle || 'No role set'} ·{' '}
                        {m.location && <span>📍 {m.location} · </span>}
                        {m.orgUnit  && <span>🏢 {m.orgUnit} · </span>}
                        <span>⏱ {tenureLabel(m.tenureMonths)} tenure</span>
                      </div>
                    </div>
                    <div style={{ display: 'flex', gap: 12, alignItems: 'center' }}>
                      {/* Readiness bar */}
                      <div style={{ textAlign: 'right' }}>
                        <div style={{
                          fontSize: 18, fontWeight: 800,
                          color: m.skillReadinessPercent >= 75 ? '#16a34a'
                               : m.skillReadinessPercent >= 50 ? '#d97706' : '#dc2626'
                        }}>
                          {m.skillReadinessPercent.toFixed(0)}%
                        </div>
                        <div style={{ fontSize: 10, color: 'var(--text-muted)' }}>Readiness</div>
                      </div>
                      <span style={{ color: 'var(--text-muted)' }}>
                        {expandedMember === m.userId ? '▲' : '▼'}
                      </span>
                    </div>
                  </div>

                  {/* Summary chips */}
                  <div style={{ display: 'flex', gap: 10, marginTop: 10, flexWrap: 'wrap' }}>
                    {[
                      { label: `${m.totalSkills} skills`, color: '#3b82f6' },
                      { label: `${m.requiredSkillsMet} req met`, color: '#16a34a' },
                      { label: `${m.requiredSkillsMissing} gaps`, color: '#dc2626' },
                      { label: `${m.completedCourses} courses`, color: '#7c3aed' },
                      { label: `${m.activeCertifications} certs`, color: '#d97706' },
                    ].map(c => (
                      <span key={c.label} style={{
                        fontSize: 11, padding: '2px 10px', borderRadius: 999, fontWeight: 600,
                        background: c.color + '15', color: c.color, border: `1px solid ${c.color}30`
                      }}>{c.label}</span>
                    ))}
                  </div>

                  {/* Readiness progress bar */}
                  <div style={{ marginTop: 10 }}>
                    <div style={{ height: 6, background: '#f1f5f9', borderRadius: 3, overflow: 'hidden' }}>
                      <div style={{
                        width: `${m.skillReadinessPercent}%`, height: '100%', borderRadius: 3,
                        background: m.skillReadinessPercent >= 75 ? '#16a34a'
                                  : m.skillReadinessPercent >= 50 ? '#d97706' : '#dc2626',
                        transition: 'width 0.4s'
                      }} />
                    </div>
                  </div>

                  {/* Expanded drill-down */}
                  {expandedMember === m.userId && m.topGaps.length > 0 && (
                    <div style={{
                      marginTop: 14, padding: '12px 16px', background: '#fef2f2',
                      borderRadius: 8, border: '1px solid #fecaca'
                    }}>
                      <div style={{ fontWeight: 700, fontSize: 13, marginBottom: 8, color: '#dc2626' }}>
                        🎯 Top {m.topGaps.length} Skill Gap{m.topGaps.length !== 1 ? 's' : ''} to Address
                      </div>
                      <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                        {m.topGaps.map((g, i) => (
                          <span key={i} style={{
                            padding: '4px 12px', borderRadius: 999, fontSize: 12,
                            fontWeight: 600, background: '#fff', color: '#dc2626',
                            border: '1px solid #fecaca'
                          }}>
                            {i + 1}. {g}
                          </span>
                        ))}
                      </div>
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}

          {/* ══ TAB: Gap Clusters & Learning (AC3) ══ */}
          {tab === 'gaps' && (
            <div>
              {data.gapClusters.length === 0 ? (
                <div className="card"><div className="empty-state">
                  <div className="empty-icon">🎉</div>
                  <div className="empty-title">No shared skill gaps</div>
                  <div className="empty-desc">
                    Your team members don't share common skill deficiencies
                  </div>
                </div></div>
              ) : (
                <>
                  <div style={{ marginBottom: 14, fontSize: 13, color: 'var(--text-muted)' }}>
                    Gap clusters highlight skills that <strong>multiple team members</strong> are missing —
                    prioritise these for group training to maximise ROI.
                  </div>
                  {data.gapClusters.map((cluster, ci) => (
                    <div key={cluster.skillId} className="card" style={{
                      marginBottom: 14,
                      borderLeft: `4px solid ${SEVERITY_COLOR[cluster.severity] || '#6b7280'}`
                    }}>
                      <div style={{
                        display: 'flex', justifyContent: 'space-between',
                        alignItems: 'flex-start', marginBottom: 12
                      }}>
                        <div>
                          <div style={{ display: 'flex', alignItems: 'center', gap: 10, marginBottom: 4 }}>
                            <span style={{ fontWeight: 800, fontSize: 16 }}>{cluster.skillName}</span>
                            {cluster.skillCategory && (
                              <span style={{
                                fontSize: 11, background: '#f3f4f6', color: '#6b7280',
                                padding: '2px 8px', borderRadius: 4
                              }}>
                                {cluster.skillCategory}
                              </span>
                            )}
                            <span style={{
                              fontSize: 11, fontWeight: 700, padding: '2px 10px', borderRadius: 999,
                              background: SEVERITY_COLOR[cluster.severity] + '15',
                              color: SEVERITY_COLOR[cluster.severity],
                              border: `1px solid ${SEVERITY_COLOR[cluster.severity]}40`
                            }}>
                              {cluster.severity} PRIORITY
                            </span>
                          </div>
                          <div style={{ fontSize: 13, color: 'var(--text-muted)' }}>
                            <strong style={{ color: SEVERITY_COLOR[cluster.severity] }}>
                              {cluster.affectedMemberCount}
                            </strong> of {data.teamSize} team members have this gap
                          </div>
                        </div>
                        <button className="btn btn-secondary btn-sm"
                          onClick={() => setExpandedCluster(expandedCluster === ci ? null : ci)}>
                          {expandedCluster === ci ? '▲ Hide' : '▼ Detail'}
                        </button>
                      </div>

                      {/* Affected members chips */}
                      <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', marginBottom: 12 }}>
                        {cluster.affectedMembers.map((name, ni) => (
                          <span key={ni} style={{
                            fontSize: 11, padding: '2px 10px', borderRadius: 999,
                            background: '#fef2f2', color: '#dc2626', border: '1px solid #fecaca',
                            fontWeight: 500
                          }}>{name}</span>
                        ))}
                      </div>

                      {/* Suggested courses — always shown */}
                      {cluster.suggestedCourses.length > 0 && (
                        <div>
                          <div style={{ fontWeight: 700, fontSize: 13, marginBottom: 8, color: '#1e293b' }}>
                            📚 Suggested Courses to Close This Gap
                          </div>
                          <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                            {cluster.suggestedCourses.map(course => (
                              <div key={course.courseId} style={{
                                display: 'flex', justifyContent: 'space-between',
                                alignItems: 'center', padding: '10px 14px',
                                background: '#f8fafc', borderRadius: 8,
                                border: '1px solid var(--border)', flexWrap: 'wrap', gap: 8
                              }}>
                                <div>
                                  <div style={{ fontWeight: 600, fontSize: 13 }}>{course.courseTitle}</div>
                                  <div style={{ fontSize: 11, color: 'var(--text-muted)', marginTop: 2 }}>
                                    {course.category} ·{' '}
                                    {course.modality?.replace('_', ' ')} ·{' '}
                                    {course.durationHours}h
                                    {course.rating > 0 && ` · ⭐ ${course.rating.toFixed(1)}`}
                                  </div>
                                  <div style={{ fontSize: 11, color: '#7c3aed', marginTop: 2 }}>
                                    {course.reason}
                                  </div>
                                </div>
                                <a href={`/courses?id=${course.courseId}`}
                                  className="btn btn-primary btn-sm"
                                  style={{ flexShrink: 0 }}>
                                  Assign →
                                </a>
                              </div>
                            ))}
                          </div>
                        </div>
                      )}

                      {cluster.suggestedCourses.length === 0 && (
                        <div style={{
                          padding: '10px 14px', background: '#fffbeb',
                          borderRadius: 8, fontSize: 13, color: '#92400e'
                        }}>
                          ⚠️ No published courses found for this skill. Consider adding a course
                          that covers <strong>{cluster.skillName}</strong>.
                        </div>
                      )}

                      {/* Expanded detail */}
                      {expandedCluster === ci && (
                        <div style={{
                          marginTop: 14, padding: '12px 14px', background: '#f8fafc',
                          borderRadius: 8, fontSize: 12, color: 'var(--text-muted)'
                        }}>
                          <strong>Gap cluster #{ci + 1}</strong> — Skill ID {cluster.skillId}<br />
                          Affected {cluster.affectedMemberCount}/{data.teamSize} members (
                          {Math.round((cluster.affectedMemberCount / data.teamSize) * 100)}% of team)
                        </div>
                      )}
                    </div>
                  ))}

                  {/* Overall recommendation */}
                  <div className="card" style={{ background: '#eff6ff', border: '1px solid #bfdbfe' }}>
                    <h3 style={{ margin: '0 0 10px', color: '#1d4ed8', fontSize: 15 }}>
                      📋 Manager Action Plan
                    </h3>
                    <ul style={{ margin: 0, paddingLeft: 20, fontSize: 13, lineHeight: 2, color: '#374151' }}>
                      {data.gapClusters.filter(c => c.severity === 'HIGH').length > 0 && (
                        <li>
                          <strong>Immediate:</strong> Schedule group training for{' '}
                          {data.gapClusters.filter(c => c.severity === 'HIGH')
                            .map(c => c.skillName).join(', ')} —
                          flagged HIGH priority (affects &gt;50% of team)
                        </li>
                      )}
                      {data.gapClusters.filter(c => c.severity === 'MEDIUM').length > 0 && (
                        <li>
                          <strong>This quarter:</strong> Address MEDIUM priority gaps:{' '}
                          {data.gapClusters.filter(c => c.severity === 'MEDIUM')
                            .map(c => c.skillName).join(', ')}
                        </li>
                      )}
                      <li>
                        <strong>Individual plans:</strong>{' '}
                        {data.memberSummaries.filter(m => m.requiredSkillsMissing > 0)
                          .map(m => m.fullName.split(' ')[0]).join(', ')}{' '}
                        need personalised learning paths
                      </li>
                    </ul>
                  </div>
                </>
              )}
            </div>
          )}
        </>
      )}
    </div>
  );
};

export default TeamSkillsDashboardPage;
