import React, { useEffect, useState, useCallback } from 'react';
import { dashboardApi } from '../api/dashboardApi';
import {
  Kpi, KpiTrend, TimeSeriesPoint, RoiSummary, CourseRoi,
  RoiTier, ScheduledReportConfig,
} from '../types';

// ── Helpers ───────────────────────────────────────────────────────────────────
const fmt   = (n: number) => (n || 0).toLocaleString();
const pct   = (n: number) => `${(n || 0).toFixed(1)}%`;
const money = (n: number) =>
  `$${(n || 0).toLocaleString('en-US', { minimumFractionDigits: 0, maximumFractionDigits: 0 })}`;

// ── SVG bar/line chart ─────────────────────────────────────────────────────────
const TrendChart: React.FC<{
  series: TimeSeriesPoint[];
  color: string;
  title: string;
  unit?: string;
  isMoney?: boolean;
}> = ({ series, color, title, unit = '', isMoney = false }) => {
  // Hook MUST be before any early return (Rules of Hooks)
  const [hovered, setHovered] = useState<number | null>(null);

  if (!series || series.length === 0) return (
    <div style={{ textAlign: 'center', color: 'var(--text-muted)', padding: 20, fontSize: 13 }}>
      No data for this period
    </div>
  );

  const W = 480, H = 160, PAD = { t: 16, r: 12, b: 36, l: 44 };
  const chartW = W - PAD.l - PAD.r;
  const chartH = H - PAD.t - PAD.b;

  const allActuals = series.map(p => p.actual);
  const allTargets = series.map(p => p.target);
  const maxVal = Math.max(...allActuals, ...allTargets, 1);

  const scaleY = (v: number) => chartH - (v / maxVal) * chartH;
  const barW   = Math.max(8, Math.floor(chartW / series.length) - 4);
  const cx     = (i: number) => PAD.l + (i / series.length) * chartW + chartW / series.length / 2;
  const fmtVal = (v: number) => isMoney ? `$${Math.round(v).toLocaleString()}` : Math.round(v).toString();

  return (
    <div>
      <div style={{ fontSize: 13, fontWeight: 600, marginBottom: 8, color: '#1e293b' }}>
        {title}
        {unit && <span style={{ fontWeight: 400, color: 'var(--text-muted)', marginLeft: 4 }}>{unit}</span>}
      </div>
      <div style={{ overflowX: 'auto' }}>
        <svg viewBox={`0 0 ${W} ${H}`} style={{ width: '100%', maxWidth: W, display: 'block', minWidth: 320 }}>
          {/* Y-axis gridlines */}
          {[0, 0.25, 0.5, 0.75, 1].map(frac => {
            const y = PAD.t + chartH * (1 - frac);
            const val = maxVal * frac;
            return (
              <g key={frac}>
                <line x1={PAD.l} y1={y} x2={W - PAD.r} y2={y}
                  stroke="#e2e8f0" strokeWidth="0.5" strokeDasharray="4,3" />
                <text x={PAD.l - 4} y={y + 4} textAnchor="end" fontSize="9" fill="#94a3b8">
                  {fmtVal(val)}
                </text>
              </g>
            );
          })}

          {/* Target line */}
          {series[0]?.target > 0 && (() => {
            const ty = PAD.t + scaleY(series[0].target);
            return (
              <>
                <line x1={PAD.l} y1={ty} x2={W - PAD.r} y2={ty}
                  stroke="#f59e0b" strokeWidth="1.5" strokeDasharray="6,3" />
                <text x={W - PAD.r + 2} y={ty + 4} fontSize="8" fill="#f59e0b">Target</text>
              </>
            );
          })()}

          {/* Bars (actual) */}
          {series.map((pt, i) => {
            const x   = cx(i) - barW / 2;
            const bH  = Math.max(1, (pt.actual / maxVal) * chartH);
            const y   = PAD.t + chartH - bH;
            const positive = pt.variance >= 0;
            const barColor = pt.actual === 0 ? '#e2e8f0'
              : positive ? color : color + '99';
            return (
              <g key={i}>
                <rect x={x} y={y} width={barW} height={bH}
                  fill={barColor} rx="2" opacity={hovered === i ? 0.7 : 1}
                  style={{ cursor: 'pointer' }}
                  onMouseEnter={() => setHovered(i)}
                  onMouseLeave={() => setHovered(null)}
                />
                {/* Variance indicator dot above bar */}
                {pt.actual > 0 && (
                  <circle cx={cx(i)} cy={y - 4} r="3"
                    fill={positive ? '#16a34a' : '#dc2626'} />
                )}
              </g>
            );
          })}

          {/* X-axis labels */}
          {series.map((pt, i) => (
            <text key={i} x={cx(i)} y={H - 4} textAnchor="middle" fontSize="9" fill="#94a3b8">
              {pt.label.split(' ')[0]}
            </text>
          ))}

          {/* Hover tooltip */}
          {hovered !== null && hovered < series.length && (() => {
            const pt = series[hovered];
            const tx = Math.min(Math.max(cx(hovered), PAD.l + 60), W - 80);
            const ty2 = PAD.t + 10;
            const positive = pt.variance >= 0;
            return (
              <g>
                <rect x={tx - 60} y={ty2 - 10} width={120} height={52} rx="4"
                  fill="#1e293b" opacity="0.92" />
                <text x={tx} y={ty2 + 4}  textAnchor="middle" fontSize="9" fill="#f1f5f9" fontWeight="700">
                  {pt.label}
                </text>
                <text x={tx} y={ty2 + 16} textAnchor="middle" fontSize="9" fill="#f1f5f9">
                  Actual: {fmtVal(pt.actual)}
                </text>
                <text x={tx} y={ty2 + 27} textAnchor="middle" fontSize="9" fill="#fde68a">
                  Target: {fmtVal(pt.target)}
                </text>
                <text x={tx} y={ty2 + 38} textAnchor="middle" fontSize="9"
                  fill={positive ? '#86efac' : '#fca5a5'}>
                  {positive ? '▲' : '▼'} {fmtVal(Math.abs(pt.variance))}
                  {' '}({positive ? '+' : ''}{pt.variancePct.toFixed(1)}%)
                </text>
              </g>
            );
          })()}
        </svg>
      </div>
      {/* Legend */}
      <div style={{ display: 'flex', gap: 16, marginTop: 4, fontSize: 11, flexWrap: 'wrap' }}>
        <span style={{ display: 'flex', alignItems: 'center', gap: 4 }}>
          <span style={{ width: 10, height: 10, background: color, borderRadius: 2, display: 'inline-block' }} />
          Actual
        </span>
        <span style={{ display: 'flex', alignItems: 'center', gap: 4 }}>
          <span style={{ width: 16, borderTop: '2px dashed #f59e0b', display: 'inline-block' }} />
          Target
        </span>
        <span style={{ display: 'flex', alignItems: 'center', gap: 4 }}>
          <span style={{ width: 8, height: 8, background: '#16a34a', borderRadius: '50%', display: 'inline-block' }} />
          ≥ Target
        </span>
        <span style={{ display: 'flex', alignItems: 'center', gap: 4 }}>
          <span style={{ width: 8, height: 8, background: '#dc2626', borderRadius: '50%', display: 'inline-block' }} />
          Below target
        </span>
      </div>
    </div>
  );
};

// ── Variance summary row ──────────────────────────────────────────────────────
const VarianceSummary: React.FC<{ series: TimeSeriesPoint[] }> = ({ series }) => {
  if (!series?.length) return null;
  const positive = series.filter(p => p.variance >= 0).length;
  const negative = series.length - positive;
  const avgVar   = series.reduce((s, p) => s + p.variancePct, 0) / series.length;
  return (
    <div style={{ display: 'flex', gap: 12, marginTop: 8, flexWrap: 'wrap' }}>
      <span style={{ fontSize: 11, color: '#16a34a', fontWeight: 600 }}>
        ✅ {positive} months on/above target
      </span>
      <span style={{ fontSize: 11, color: '#dc2626', fontWeight: 600 }}>
        ❌ {negative} months below target
      </span>
      <span style={{ fontSize: 11, color: 'var(--text-muted)' }}>
        Avg variance: <strong style={{ color: avgVar >= 0 ? '#16a34a' : '#dc2626' }}>
          {avgVar >= 0 ? '+' : ''}{avgVar.toFixed(1)}%
        </strong>
      </span>
    </div>
  );
};

// ── ROI tier badge ────────────────────────────────────────────────────────────
const ROI_TIER: Record<RoiTier, { color: string; bg: string; label: string }> = {
  EXCELLENT: { color: '#16a34a', bg: '#f0fdf4', label: '🏆 Excellent' },
  GOOD:      { color: '#2563eb', bg: '#eff6ff', label: '👍 Good' },
  FAIR:      { color: '#d97706', bg: '#fffbeb', label: '⚠️ Fair' },
  POOR:      { color: '#dc2626', bg: '#fef2f2', label: '📉 Poor' },
};
const RoiTierBadge: React.FC<{ tier: RoiTier }> = ({ tier }) => {
  const cfg = ROI_TIER[tier] || ROI_TIER.FAIR;
  return (
    <span style={{ background: cfg.bg, color: cfg.color, border: `1px solid ${cfg.color}40`,
      borderRadius: 999, padding: '2px 10px', fontSize: 11, fontWeight: 700 }}>
      {cfg.label}
    </span>
  );
};

// ── Main component ─────────────────────────────────────────────────────────────
type Tab = 'overview' | 'trends' | 'roi' | 'reports';

const KpiDashboard: React.FC = () => {
  const [tab, setTab]   = useState<Tab>('overview');
  const [year, setYear] = useState(new Date().getFullYear());

  const [kpi,     setKpi]     = useState<Kpi | null>(null);
  const [trend,   setTrend]   = useState<KpiTrend | null>(null);
  const [roi,     setRoi]     = useState<RoiSummary | null>(null);
  const [reports, setReports] = useState<ScheduledReportConfig[]>([]);

  const [loading,       setLoading]       = useState(true);
  const [trendLoading,  setTrendLoading]  = useState(false);
  const [roiLoading,    setRoiLoading]    = useState(false);
  const [reportsLoading,setReportsLoading]= useState(false);
  const [error,         setError]         = useState('');
  const [msg,           setMsg]           = useState<{ type: 'success' | 'danger'; text: string } | null>(null);

  const [csvLoading,    setCsvLoading]    = useState(false);

  // Report form
  const [showReportForm, setShowReportForm] = useState(false);
  const [reportForm, setReportForm] = useState({ recipientEmail: '', recipientName: '', schedule: 'MONTHLY' });

  // ROI filters
  const [sortField, setSortField]     = useState<keyof CourseRoi>('roiIndex');
  const [sortAsc,   setSortAsc]       = useState(false);
  const [catFilter, setCatFilter]     = useState('');
  const [tierFilter,setTierFilter]    = useState('');
  const [selectedCourse, setSelectedCourse] = useState<CourseRoi | null>(null);

  const flash = (type: 'success' | 'danger', text: string) => {
    setMsg({ type, text });
    setTimeout(() => setMsg(null), 6000);
  };

  const loadKpi = useCallback(async () => {
    try {
      const r = await dashboardApi.getKpis();
      if (r.success) setKpi(r.data);
      else setError(r.error || 'Access denied');
    } catch { setError('Failed to load KPIs'); }
    finally { setLoading(false); }
  }, []);

  const loadTrend = useCallback(async () => {
    setTrendLoading(true);
    try {
      const r = await dashboardApi.getKpiTrend(year);
      if (r.success) setTrend(r.data);
      else flash('danger', r.error || 'Failed to load trend');
    } catch { flash('danger', 'Failed to load trend data'); }
    finally { setTrendLoading(false); }
  }, [year]);

  const loadRoi = useCallback(async () => {
    setRoiLoading(true);
    try {
      const r = await dashboardApi.getRoiSummary(year);
      if (r.success) setRoi(r.data);
    } catch { flash('danger', 'Failed to load ROI'); }
    finally { setRoiLoading(false); }
  }, [year]);

  const loadReports = useCallback(async () => {
    setReportsLoading(true);
    try {
      const r = await dashboardApi.getScheduledReports();
      if (r.success) setReports(r.data);
    } catch { flash('danger', 'Failed to load report schedules'); }
    finally { setReportsLoading(false); }
  }, []);

  useEffect(() => { loadKpi(); }, []);
  useEffect(() => { if (tab === 'trends') loadTrend(); }, [tab, year]);
  useEffect(() => { if (tab === 'roi')     loadRoi();   }, [tab, year]);
  useEffect(() => { if (tab === 'reports') loadReports();}, [tab]);

  const handleDownloadCsv = async () => {
    setCsvLoading(true);
    try { await dashboardApi.downloadCsv(year); }
    catch { flash('danger', 'CSV download failed'); }
    finally { setCsvLoading(false); }
  };

  const handleCreateReport = async () => {
    if (!reportForm.recipientEmail) { flash('danger', 'Email is required'); return; }
    try {
      const r = await dashboardApi.createScheduledReport(reportForm);
      if (r.success) {
        setReports(prev => [...prev, r.data]);
        setShowReportForm(false);
        setReportForm({ recipientEmail: '', recipientName: '', schedule: 'MONTHLY' });
        flash('success', 'Report schedule created');
      }
    } catch (e: any) { flash('danger', e.response?.data?.error || 'Failed'); }
  };

  const handleToggle = async (id: number) => {
    try {
      const r = await dashboardApi.toggleReport(id);
      if (r.success) setReports(prev => prev.map(x => x.id === id ? r.data : x));
    } catch { flash('danger', 'Toggle failed'); }
  };

  const handleDelete = async (id: number) => {
    if (!window.confirm('Delete this report schedule?')) return;
    try {
      await dashboardApi.deleteReport(id);
      setReports(prev => prev.filter(x => x.id !== id));
      flash('success', 'Deleted');
    } catch { flash('danger', 'Delete failed'); }
  };

  const handleSendNow = async (id: number) => {
    try {
      await dashboardApi.sendReportNow(id);
      flash('success', 'Report sent (check server logs if mail is disabled)');
      loadReports();
    } catch { flash('danger', 'Send failed'); }
  };

  if (loading) return <div className="loading-container"><div className="spinner"></div></div>;
  if (error)   return <div className="alert alert-danger">{error}</div>;
  if (!kpi)    return null;

  const TABS: { key: Tab; label: string }[] = [
    { key: 'overview', label: '📊 Overview' },
    { key: 'trends',   label: '📈 Trends & Variance' },
    { key: 'roi',      label: '💹 ROI Analysis' },
    { key: 'reports',  label: '📧 Scheduled Reports' },
  ];

  const filteredCourses = (roi?.courseBreakdown || [])
    .filter(c => (!catFilter  || c.category === catFilter) &&
                 (!tierFilter || c.roiTier === tierFilter))
    .sort((a, b) => {
      const av = a[sortField] as number, bv = b[sortField] as number;
      return sortAsc ? av - bv : bv - av;
    });
  const cats = Array.from(new Set((roi?.courseBreakdown || []).map(c => c.category).filter(Boolean) as string[]));

  const SortTh: React.FC<{ field: keyof CourseRoi; label: string }> = ({ field, label }) => (
    <th style={{ cursor: 'pointer', whiteSpace: 'nowrap' }}
      onClick={() => { if (sortField === field) { setSortAsc(a => !a); } else { setSortField(field); setSortAsc(false); } }}>
      {label} <span style={{ opacity: sortField === field ? 1 : 0.3 }}>{sortField === field ? (sortAsc ? '▲' : '▼') : '⇅'}</span>
    </th>
  );

  return (
    <div>
      {/* Header */}
      <div className="page-header" style={{ flexWrap: 'wrap', gap: 10 }}>
        <div>
          <h1 className="page-title">KPI &amp; Reporting</h1>
          <p className="page-subtitle">Platform metrics, time-series trends, ROI, and scheduled reports</p>
        </div>
        <div style={{ display: 'flex', gap: 10, alignItems: 'center', flexWrap: 'wrap' }}>
          {(tab === 'trends' || tab === 'roi') && (
            <select className="form-control" style={{ width: 100 }} value={year}
              onChange={e => setYear(Number(e.target.value))}>
              {[0, 1, 2].map(i => {
                const y = new Date().getFullYear() - i;
                return <option key={y} value={y}>{y}</option>;
              })}
            </select>
          )}
          {tab === 'trends' && (
            <button className="btn btn-primary" disabled={csvLoading} onClick={handleDownloadCsv}>
              {csvLoading ? '⏳ Generating...' : '⬇️ Download CSV'}
            </button>
          )}
        </div>
      </div>

      {msg && (
        <div className={`alert alert-${msg.type}`} style={{ marginBottom: 16, position: 'relative' }}>
          {msg.text}
          <button onClick={() => setMsg(null)} style={{ position: 'absolute', right: 12, top: 8, background: 'none', border: 'none', cursor: 'pointer' }}>✕</button>
        </div>
      )}

      {/* Tabs */}
      <div style={{ display: 'flex', gap: 4, marginBottom: 24, borderBottom: '2px solid var(--border)', flexWrap: 'wrap' }}>
        {TABS.map(t => (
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
      {tab === 'overview' && (
        <>
          <div className="stats-grid stats-grid-4" style={{ marginBottom: 24 }}>
            {[
              { icon: '👥', label: 'Total Users',       value: fmt(kpi.totalUsers),       color: 'blue' },
              { icon: '📚', label: 'Total Courses',     value: fmt(kpi.totalCourses),     color: 'purple' },
              { icon: '📅', label: 'Total Sessions',    value: fmt(kpi.totalSessions),    color: 'orange' },
              { icon: '📝', label: 'Total Enrollments', value: fmt(kpi.totalEnrollments), color: 'green' },
            ].map(s => (
              <div key={s.label} className="stat-card">
                <div className={`stat-icon ${s.color}`}>{s.icon}</div>
                <div><div className="stat-value">{s.value}</div><div className="stat-label">{s.label}</div></div>
              </div>
            ))}
          </div>

          <div className="stats-grid stats-grid-3" style={{ marginBottom: 24 }}>
            {[
              { label: 'Enrollment Rate',    value: kpi.enrollmentRate,   color: 'var(--primary)' },
              { label: 'Completion Rate',    value: kpi.completionRate,   color: 'var(--success)' },
              { label: 'Certification Rate', value: kpi.certificationRate,color: 'var(--info)' },
            ].map(r => (
              <div key={r.label} className="card">
                <div style={{ fontSize: 38, fontWeight: 800, color: r.color }}>{pct(r.value)}</div>
                <div style={{ fontSize: 13, color: 'var(--text-muted)' }}>{r.label}</div>
                <div className="progress-bar" style={{ marginTop: 12 }}>
                  <div className="progress-fill" style={{ width: `${r.value}%`, background: r.color }} />
                </div>
              </div>
            ))}
          </div>

          <div className="content-grid content-grid-2">
            <div className="card">
              <h3 style={{ marginBottom: 16, fontSize: 15 }}>📅 This Month</h3>
              {[
                { label: 'New Enrollments',       value: fmt(kpi.enrollmentsThisMonth),   icon: '📝' },
                { label: 'Completions',           value: fmt(kpi.completionsThisMonth),   icon: '✅' },
                { label: 'Certifications Issued', value: fmt(kpi.certificationsThisMonth),icon: '🏆' },
                { label: 'Open Support Cases',    value: fmt(kpi.openSupportCases),       icon: '🎫' },
              ].map(m => (
                <div key={m.label} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '10px 0', borderBottom: '1px solid var(--border)' }}>
                  <span style={{ color: 'var(--text-muted)' }}>{m.icon} {m.label}</span>
                  <strong style={{ fontSize: 16 }}>{m.value}</strong>
                </div>
              ))}
            </div>
            <div className="card">
              <h3 style={{ marginBottom: 16, fontSize: 15 }}>💰 Cost Attribution ({new Date().getFullYear()})</h3>
              <div style={{ fontSize: 32, fontWeight: 800, color: 'var(--primary)' }}>{money(kpi.totalCostThisYear)}</div>
              <div style={{ fontSize: 12, color: 'var(--text-muted)', marginBottom: 16 }}>
                Avg per learner: <strong>{money(kpi.avgCostPerLearner)}</strong>
              </div>
              {Object.entries(kpi.costByDepartment || {}).map(([dept, cost]) => {
                const w = kpi.totalCostThisYear > 0 ? (cost / kpi.totalCostThisYear * 100) : 0;
                return (
                  <div key={dept} style={{ marginBottom: 10 }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 12, marginBottom: 4 }}>
                      <span>{dept}</span><span style={{ fontWeight: 600 }}>{money(cost)}</span>
                    </div>
                    <div className="progress-bar"><div className="progress-fill" style={{ width: `${w}%` }} /></div>
                  </div>
                );
              })}
            </div>
          </div>

          {kpi.topCourses && kpi.topCourses.length > 0 && (
            <div className="card" style={{ marginTop: 20 }}>
              <h3 style={{ marginBottom: 16, fontSize: 15 }}>🏅 Top Courses by Enrollment</h3>
              <div className="table-wrapper">
                <table>
                  <thead><tr><th>#</th><th>Course</th><th>Enrolled</th><th>Completed</th><th>Rate</th></tr></thead>
                  <tbody>
                    {kpi.topCourses.map((c, i) => (
                      <tr key={c.courseId}>
                        <td style={{ fontWeight: 700, color: i < 3 ? 'var(--accent)' : 'var(--text-muted)' }}>
                          {i === 0 ? '🥇' : i === 1 ? '🥈' : i === 2 ? '🥉' : `#${i + 1}`}
                        </td>
                        <td><strong>{c.courseTitle}</strong></td>
                        <td>{fmt(c.enrollmentCount)}</td>
                        <td>{fmt(c.completionCount)}</td>
                        <td>
                          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                            <div className="progress-bar" style={{ width: 80 }}>
                              <div className="progress-fill" style={{ width: `${c.completionRate}%` }} />
                            </div>
                            <span style={{ fontSize: 12, fontWeight: 600 }}>{pct(c.completionRate)}</span>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </>
      )}

      {/* ══ TAB: Trends & Variance (US13 AC1) ══ */}
      {tab === 'trends' && (
        trendLoading ? <div className="loading-container"><div className="spinner"></div></div> :
        !trend ? (
          <div className="card"><div className="empty-state">
            <div className="empty-icon">📈</div>
            <div className="empty-title">No trend data</div>
            <div className="empty-desc">No events recorded for {year} yet</div>
          </div></div>
        ) : (
          <>
            {/* Year totals */}
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill,minmax(160px,1fr))', gap: 14, marginBottom: 20 }}>
              {[
                { label: 'Total Enrollments',    value: fmt(trend.yearTotalEnrollments),    color: '#3b82f6' },
                { label: 'Total Completions',    value: fmt(trend.yearTotalCompletions),    color: '#16a34a' },
                { label: 'Total Certifications', value: fmt(trend.yearTotalCertifications), color: '#7c3aed' },
                { label: 'Avg Completion Rate',  value: pct(trend.avgCompletionRate),       color: '#d97706' },
                { label: 'Total Training Spend', value: money(trend.yearTotalSpend),        color: '#ef4444' },
              ].map(s => (
                <div key={s.label} className="card" style={{ textAlign: 'center' }}>
                  <div style={{ fontSize: 22, fontWeight: 800, color: s.color }}>{s.value}</div>
                  <div style={{ fontSize: 11, color: 'var(--text-muted)', marginTop: 4 }}>{s.label}</div>
                </div>
              ))}
            </div>

            {/* Time-series charts */}
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16, marginBottom: 20 }}>
              {[
                { key: 'enrollments',    color: '#3b82f6', title: 'Monthly Enrollments' },
                { key: 'completions',    color: '#16a34a', title: 'Monthly Completions' },
                { key: 'certifications', color: '#7c3aed', title: 'Monthly Certifications' },
                { key: 'monthlySpend',   color: '#ef4444', title: 'Monthly Training Spend', isMoney: true },
              ].map(({ key, color, title, isMoney }) => {
                const series = (trend as any)[key] as TimeSeriesPoint[];
                return (
                  <div key={key} className="card">
                    <TrendChart series={series} color={color} title={title} isMoney={isMoney} />
                    <VarianceSummary series={series} />
                  </div>
                );
              })}
            </div>

            {/* Segmentation */}
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 16, marginBottom: 20 }}>
              <div className="card">
                <h3 style={{ margin: '0 0 14px', fontSize: 15 }}>🏢 Completion Rate by Department</h3>
                {Object.keys(trend.completionRateByDept || {}).length === 0 ? (
                  <div style={{ color: 'var(--text-muted)', fontSize: 13 }}>No dept data for {year}</div>
                ) : Object.entries(trend.completionRateByDept).sort((a, b) => b[1] - a[1]).map(([dept, rate]) => (
                  <div key={dept} style={{ marginBottom: 10 }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 12, marginBottom: 4 }}>
                      <span style={{ fontWeight: 500 }}>{dept}</span>
                      <span style={{ fontWeight: 700, color: rate >= 70 ? '#16a34a' : '#d97706' }}>{pct(rate)}</span>
                    </div>
                    <div style={{ height: 6, background: '#f1f5f9', borderRadius: 3, overflow: 'hidden' }}>
                      <div style={{ width: `${rate}%`, height: '100%', background: rate >= 70 ? '#16a34a' : '#d97706', borderRadius: 3 }} />
                    </div>
                  </div>
                ))}
              </div>

              <div className="card">
                <h3 style={{ margin: '0 0 14px', fontSize: 15 }}>📂 Enrollments by Category</h3>
                {Object.keys(trend.enrollmentsByCategory || {}).length === 0 ? (
                  <div style={{ color: 'var(--text-muted)', fontSize: 13 }}>No category data for {year}</div>
                ) : (() => {
                  const maxV = Math.max(...Object.values(trend.enrollmentsByCategory));
                  return Object.entries(trend.enrollmentsByCategory).map(([cat, cnt]) => (
                    <div key={cat} style={{ marginBottom: 10 }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 12, marginBottom: 4 }}>
                        <span style={{ fontWeight: 500 }}>{cat}</span>
                        <span style={{ fontWeight: 700 }}>{fmt(cnt)}</span>
                      </div>
                      <div style={{ height: 6, background: '#f1f5f9', borderRadius: 3, overflow: 'hidden' }}>
                        <div style={{ width: `${(cnt / maxV) * 100}%`, height: '100%', background: '#3b82f6', borderRadius: 3 }} />
                      </div>
                    </div>
                  ));
                })()}
              </div>

              <div className="card">
                <h3 style={{ margin: '0 0 14px', fontSize: 15 }}>👤 Completion Rate by Role</h3>
                {Object.keys(trend.completionRateByRole || {}).length === 0 ? (
                  <div style={{ color: 'var(--text-muted)', fontSize: 13 }}>No role data for {year}</div>
                ) : Object.entries(trend.completionRateByRole).sort((a, b) => b[1] - a[1]).slice(0, 8).map(([role, rate]) => (
                  <div key={role} style={{ marginBottom: 10 }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 12, marginBottom: 4 }}>
                      <span style={{ fontWeight: 500, overflow: 'hidden', textOverflow: 'ellipsis', maxWidth: 150, whiteSpace: 'nowrap' }} title={role}>{role}</span>
                      <span style={{ fontWeight: 700, color: rate >= 70 ? '#16a34a' : '#d97706' }}>{pct(rate)}</span>
                    </div>
                    <div style={{ height: 6, background: '#f1f5f9', borderRadius: 3, overflow: 'hidden' }}>
                      <div style={{ width: `${rate}%`, height: '100%', background: '#7c3aed', borderRadius: 3 }} />
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </>
        )
      )}

      {/* ══ TAB: ROI Analysis ══ */}
      {tab === 'roi' && (
        roiLoading ? <div className="loading-container"><div className="spinner"></div></div> :
        !roi ? (
          <div className="card"><div className="empty-state">
            <div className="empty-icon">💹</div><div className="empty-title">No ROI data</div>
            <div className="empty-desc">Add cost attribution records to see ROI</div>
          </div></div>
        ) : (
          <>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill,minmax(160px,1fr))', gap: 14, marginBottom: 20 }}>
              {[
                { label: 'Total Investment',   value: money(roi.totalTrainingCost),       color: '#ef4444' },
                { label: 'Estimated Value',    value: money(roi.totalEstimatedValue),      color: '#16a34a' },
                { label: 'Portfolio ROI',      value: `${roi.portfolioRoiPercent >= 0 ? '+' : ''}${roi.portfolioRoiPercent?.toFixed(1)}%`, color: roi.portfolioRoiPercent >= 0 ? '#16a34a' : '#dc2626' },
                { label: 'Avg ROI Index',      value: `${roi.avgRoiIndex?.toFixed(1)}/100`, color: '#7c3aed' },
                { label: 'Cost / Completion',  value: money(roi.avgCostPerCompletion),     color: '#3b82f6' },
              ].map(s => (
                <div key={s.label} className="card" style={{ textAlign: 'center' }}>
                  <div style={{ fontSize: 20, fontWeight: 800, color: s.color }}>{s.value}</div>
                  <div style={{ fontSize: 11, color: 'var(--text-muted)', marginTop: 4 }}>{s.label}</div>
                </div>
              ))}
            </div>

            {/* Top / Bottom */}
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16, marginBottom: 20 }}>
              <div className="card" style={{ border: '1px solid #bbf7d0' }}>
                <h3 style={{ margin: '0 0 12px', fontSize: 15, color: '#16a34a' }}>🏆 Top ROI Courses</h3>
                {(roi.topRoiCourses || []).map((c, i) => (
                  <div key={c.courseId} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '6px 0', borderBottom: '1px solid var(--border)' }}>
                    <div>
                      <div style={{ fontWeight: 600, fontSize: 13 }}>{c.courseTitle}</div>
                      <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>{c.completionCount} completions · {money(c.totalCost)}</div>
                    </div>
                    <div style={{ textAlign: 'right' }}>
                      <div style={{ fontWeight: 800, color: '#16a34a' }}>{c.roiIndex?.toFixed(0)}</div>
                      <RoiTierBadge tier={c.roiTier} />
                    </div>
                  </div>
                ))}
              </div>
              <div className="card" style={{ border: '1px solid #fecaca' }}>
                <h3 style={{ margin: '0 0 12px', fontSize: 15, color: '#dc2626' }}>📉 Needs Improvement</h3>
                {(roi.lowestRoiCourses || []).map((c, i) => (
                  <div key={c.courseId} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '6px 0', borderBottom: '1px solid var(--border)' }}>
                    <div>
                      <div style={{ fontWeight: 600, fontSize: 13 }}>{c.courseTitle}</div>
                      <div style={{ fontSize: 11, color: 'var(--text-muted)' }}>{c.completionCount} completions · {money(c.totalCost)}</div>
                    </div>
                    <div style={{ textAlign: 'right' }}>
                      <div style={{ fontWeight: 800, color: '#dc2626' }}>{c.roiIndex?.toFixed(0)}</div>
                      <RoiTierBadge tier={c.roiTier} />
                    </div>
                  </div>
                ))}
              </div>
            </div>

            {/* Full table */}
            <div className="card" style={{ padding: 0 }}>
              <div style={{ padding: '14px 20px', borderBottom: '1px solid var(--border)', display: 'flex', gap: 10, flexWrap: 'wrap', alignItems: 'center' }}>
                <h3 style={{ margin: 0, fontSize: 15, flex: 1 }}>💹 Full Course ROI Breakdown</h3>
                <select className="form-control" style={{ width: 150 }} value={catFilter} onChange={e => setCatFilter(e.target.value)}>
                  <option value="">All Categories</option>
                  {cats.map(c => <option key={c} value={c}>{c}</option>)}
                </select>
                <select className="form-control" style={{ width: 130 }} value={tierFilter} onChange={e => setTierFilter(e.target.value)}>
                  <option value="">All Tiers</option>
                  {['EXCELLENT','GOOD','FAIR','POOR'].map(t => <option key={t} value={t}>{t}</option>)}
                </select>
              </div>
              <div className="table-wrapper">
                <table>
                  <thead>
                    <tr>
                      <SortTh field="courseTitle"             label="Course" />
                      <th>Category</th>
                      <SortTh field="totalCost"              label="Cost" />
                      <SortTh field="completionRate"         label="Completion%" />
                      <SortTh field="estimatedValueGenerated" label="Est. Value" />
                      <SortTh field="roiPercent"             label="ROI%" />
                      <SortTh field="roiIndex"               label="Index" />
                      <th>Tier</th>
                      <th></th>
                    </tr>
                  </thead>
                  <tbody>
                    {filteredCourses.map(c => (
                      <tr key={c.courseId}>
                        <td><strong>{c.courseTitle}</strong></td>
                        <td style={{ fontSize: 12, color: 'var(--text-muted)' }}>{c.category}</td>
                        <td style={{ fontSize: 12 }}>{money(c.totalCost)}</td>
                        <td style={{ fontSize: 12 }}>{pct(c.completionRate)}</td>
                        <td style={{ fontSize: 12, color: '#16a34a', fontWeight: 600 }}>{money(c.estimatedValueGenerated)}</td>
                        <td style={{ fontWeight: 700, color: c.roiPercent >= 0 ? '#16a34a' : '#dc2626' }}>
                          {c.roiPercent >= 0 ? '+' : ''}{c.roiPercent?.toFixed(1)}%
                        </td>
                        <td style={{ fontWeight: 700 }}>{c.roiIndex?.toFixed(0)}</td>
                        <td><RoiTierBadge tier={c.roiTier} /></td>
                        <td>
                          <button className="btn btn-secondary btn-sm" style={{ fontSize: 11 }}
                            onClick={() => setSelectedCourse(selectedCourse?.courseId === c.courseId ? null : c)}>
                            {selectedCourse?.courseId === c.courseId ? 'Close' : 'Detail'}
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              {selectedCourse && (
                <div style={{ padding: '16px 20px', borderTop: '2px solid var(--primary)', background: '#f8fafc' }}>
                  <h4 style={{ margin: '0 0 14px' }}>{selectedCourse.courseTitle} — Detail</h4>
                  <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill,minmax(180px,1fr))', gap: 10 }}>
                    {[
                      { label: 'Total Cost',        value: money(selectedCourse.totalCost) },
                      { label: 'Cost / Learner',    value: money(selectedCourse.costPerLearner) },
                      { label: 'Cost / Completion', value: money(selectedCourse.costPerCompletion) },
                      { label: 'Enrolled',          value: fmt(selectedCourse.enrollmentCount) },
                      { label: 'Completed',         value: fmt(selectedCourse.completionCount) },
                      { label: 'Certs Issued',      value: fmt(selectedCourse.certificationCount) },
                      { label: 'Estimated Value',   value: money(selectedCourse.estimatedValueGenerated) },
                      { label: 'ROI %',             value: `${selectedCourse.roiPercent >= 0 ? '+' : ''}${selectedCourse.roiPercent?.toFixed(1)}%` },
                    ].map(({ label, value }) => (
                      <div key={label} style={{ background: '#fff', borderRadius: 6, padding: '8px 12px', border: '1px solid var(--border)' }}>
                        <div style={{ fontSize: 10, color: 'var(--text-muted)' }}>{label}</div>
                        <div style={{ fontWeight: 700, fontSize: 14 }}>{value}</div>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          </>
        )
      )}

      {/* ══ TAB: Scheduled Reports (US13 AC2) ══ */}
      {tab === 'reports' && (
        <div>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
            <div>
              <h2 style={{ margin: 0, fontSize: 18 }}>Scheduled Email Reports</h2>
              <p style={{ margin: '4px 0 0', color: 'var(--text-muted)', fontSize: 13 }}>
                CSV KPI reports are automatically emailed to subscribers on the configured cadence.
                When mail is disabled, the report is logged to the server console.
              </p>
            </div>
            <button className="btn btn-primary" onClick={() => setShowReportForm(true)}>+ Add Subscriber</button>
          </div>

          {/* Create form */}
          {showReportForm && (
            <div className="card" style={{ marginBottom: 16 }}>
              <h3 style={{ margin: '0 0 14px', fontSize: 15 }}>New Scheduled Report</h3>
              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 12 }}>
                <div>
                  <label className="form-label">Recipient Email *</label>
                  <input className="form-control" type="email" placeholder="admin@company.com"
                    value={reportForm.recipientEmail}
                    onChange={e => setReportForm(f => ({ ...f, recipientEmail: e.target.value }))} />
                </div>
                <div>
                  <label className="form-label">Recipient Name</label>
                  <input className="form-control" placeholder="e.g. L&D Admin"
                    value={reportForm.recipientName}
                    onChange={e => setReportForm(f => ({ ...f, recipientName: e.target.value }))} />
                </div>
                <div>
                  <label className="form-label">Schedule</label>
                  <select className="form-control" value={reportForm.schedule}
                    onChange={e => setReportForm(f => ({ ...f, schedule: e.target.value }))}>
                    <option value="WEEKLY">Weekly (every Monday 07:00)</option>
                    <option value="MONTHLY">Monthly (1st of month 07:00)</option>
                  </select>
                </div>
              </div>
              <div style={{ display: 'flex', gap: 10, marginTop: 14 }}>
                <button className="btn btn-secondary" onClick={() => setShowReportForm(false)}>Cancel</button>
                <button className="btn btn-primary" onClick={handleCreateReport}>💾 Create Schedule</button>
              </div>
            </div>
          )}

          {/* On-demand download */}
          <div className="card" style={{ marginBottom: 16, background: '#eff6ff', border: '1px solid #bfdbfe' }}>
            <h3 style={{ margin: '0 0 8px', color: '#1d4ed8', fontSize: 15 }}>⬇️ On-Demand Download</h3>
            <p style={{ margin: '0 0 12px', fontSize: 13, color: '#374151' }}>
              Download the full KPI CSV report for any year immediately — no email required.
            </p>
            <div style={{ display: 'flex', gap: 10, alignItems: 'center' }}>
              <select className="form-control" style={{ width: 100 }} value={year}
                onChange={e => setYear(Number(e.target.value))}>
                {[0, 1, 2].map(i => { const y = new Date().getFullYear() - i; return <option key={y} value={y}>{y}</option>; })}
              </select>
              <button className="btn btn-primary" disabled={csvLoading} onClick={handleDownloadCsv}>
                {csvLoading ? '⏳ Generating...' : `⬇️ Download ${year} CSV`}
              </button>
            </div>
          </div>

          {/* Subscribers table */}
          {reportsLoading ? (
            <div className="loading-container"><div className="spinner"></div></div>
          ) : reports.length === 0 ? (
            <div className="card"><div className="empty-state">
              <div className="empty-icon">📧</div>
              <div className="empty-title">No scheduled reports yet</div>
              <div className="empty-desc">Click "+ Add Subscriber" to set up automatic KPI email reports</div>
            </div></div>
          ) : (
            <div className="card" style={{ padding: 0 }}>
              <div className="table-wrapper">
                <table>
                  <thead>
                    <tr>
                      <th>Recipient</th>
                      <th>Schedule</th>
                      <th>Status</th>
                      <th>Last Sent</th>
                      <th>Next Send</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {reports.map(r => (
                      <tr key={r.id}>
                        <td>
                          <div style={{ fontWeight: 600 }}>{r.recipientName || r.recipientEmail}</div>
                          <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>{r.recipientEmail}</div>
                        </td>
                        <td>
                          <span style={{
                            fontSize: 11, fontWeight: 700, padding: '2px 8px', borderRadius: 4,
                            background: r.schedule === 'WEEKLY' ? '#eff6ff' : '#f0fdf4',
                            color: r.schedule === 'WEEKLY' ? '#2563eb' : '#16a34a'
                          }}>{r.schedule}</span>
                        </td>
                        <td>
                          <span style={{
                            fontSize: 11, fontWeight: 700, padding: '2px 8px', borderRadius: 999,
                            background: r.active ? '#f0fdf4' : '#f9fafb',
                            color: r.active ? '#16a34a' : '#6b7280',
                            border: `1px solid ${r.active ? '#16a34a40' : '#e5e7eb'}`
                          }}>
                            {r.active ? '✅ Active' : '⏸ Paused'}
                          </span>
                        </td>
                        <td style={{ fontSize: 12, color: 'var(--text-muted)' }}>{r.lastSentAt || '—'}</td>
                        <td style={{ fontSize: 12, color: 'var(--text-muted)' }}>{r.nextSendAt || '—'}</td>
                        <td>
                          <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                            <button className="btn btn-secondary btn-sm" style={{ fontSize: 11 }}
                              onClick={() => handleSendNow(r.id)}>
                              📨 Send Now
                            </button>
                            <button className="btn btn-secondary btn-sm" style={{ fontSize: 11 }}
                              onClick={() => handleToggle(r.id)}>
                              {r.active ? '⏸ Pause' : '▶ Resume'}
                            </button>
                            <button className="btn btn-danger btn-sm" style={{ fontSize: 11 }}
                              onClick={() => handleDelete(r.id)}>
                              🗑
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* How it works */}
          <div className="card" style={{ marginTop: 16, background: '#f0fdf4', border: '1px solid #bbf7d0' }}>
            <h4 style={{ margin: '0 0 8px', color: '#16a34a' }}>📋 How Scheduled Reports Work</h4>
            <ul style={{ margin: 0, paddingLeft: 20, fontSize: 13, color: '#374151', lineHeight: 2 }}>
              <li><strong>WEEKLY</strong> — runs every Monday at 07:00 server time</li>
              <li><strong>MONTHLY</strong> — runs on the 1st of each month at 07:00 server time</li>
              <li>Each report is a CSV file attached to an email covering the current calendar year</li>
              <li>When <code>elco.mail.enabled=false</code> (development mode), reports are logged to console instead of emailed</li>
              <li>Use <strong>Send Now</strong> to test delivery immediately</li>
            </ul>
          </div>
        </div>
      )}
    </div>
  );
};

export default KpiDashboard;
