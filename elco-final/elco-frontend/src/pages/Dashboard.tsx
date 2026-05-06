import React, { useEffect, useState } from 'react';
import { dashboardApi } from '../api/dashboardApi';
import { Dashboard as DashboardData } from '../types';
import { useAuth } from '../context/AuthContext';

const Dashboard: React.FC = () => {
  const [data, setData] = useState<DashboardData | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const { user } = useAuth();

  useEffect(() => {
    dashboardApi.getMyDashboard()
      .then(res => { if (res.success) setData(res.data); })
      .catch(() => setError('Failed to load dashboard'))
      .finally(() => setLoading(false));
  }, []);

  if (loading) return (
    <div className="loading-container">
      <div className="spinner"></div>
      <p>Loading dashboard...</p>
    </div>
  );

  if (error) return <div className="alert alert-danger">{error}</div>;
  if (!data) return null;

  const formatDate = (d: string) => new Date(d).toLocaleDateString('en-US', { month: 'short', day: 'numeric' });

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Welcome back, {data.userName.split(' ')[0]}! 👋</h1>
          <p className="page-subtitle">Here's your learning overview for today</p>
        </div>
      </div>

      {/* Stats Grid */}
      <div className="stats-grid stats-grid-4" style={{ marginBottom: 28 }}>
        <div className="stat-card">
          <div className="stat-icon blue">📝</div>
          <div>
            <div className="stat-value">{data.activeEnrollments}</div>
            <div className="stat-label">Active Enrollments</div>
          </div>
        </div>
        <div className="stat-card">
          <div className="stat-icon green">✅</div>
          <div>
            <div className="stat-value">{data.completedCourses}</div>
            <div className="stat-label">Completed Courses</div>
          </div>
        </div>
        <div className="stat-card">
          <div className="stat-icon orange">🏆</div>
          <div>
            <div className="stat-value">{data.activeCertifications}</div>
            <div className="stat-label">Certifications</div>
          </div>
        </div>
        <div className="stat-card">
          <div className="stat-icon purple">⚡</div>
          <div>
            <div className="stat-value">{data.totalSkills}</div>
            <div className="stat-label">Skills Acquired</div>
          </div>
        </div>
      </div>

      {/* Alerts */}
      {data.expiringSoonCertifications > 0 && (
        <div className="alert alert-warning" style={{ marginBottom: 20 }}>
          ⚠️ You have <strong>{data.expiringSoonCertifications}</strong> certification(s) expiring within 30 days.
          <a href="/certifications" style={{ marginLeft: 8 }}>View →</a>
        </div>
      )}

      {data.skillGapCount > 0 && (
        <div className="alert alert-info" style={{ marginBottom: 20 }}>
          📈 Your skill gap analysis shows <strong>{data.skillGapCount}</strong> skills to develop.
          <a href="/skill-gap" style={{ marginLeft: 8 }}>View Analysis →</a>
        </div>
      )}

      <div className="content-grid content-grid-2">
        {/* Upcoming Enrollments */}
        <div className="card">
          <div className="section-header">
            <h3 className="section-title">📅 Upcoming Courses</h3>
            <a href="/my-enrollments" className="btn btn-secondary btn-sm">View All</a>
          </div>
          {data.upcomingEnrollments.length === 0 ? (
            <div className="empty-state" style={{ padding: 24 }}>
              <div className="empty-icon" style={{ fontSize: 32 }}>📅</div>
              <div className="empty-title">No upcoming courses</div>
              <div className="empty-desc">
                <a href="/courses">Browse courses →</a>
              </div>
            </div>
          ) : (
            <div>
              {data.upcomingEnrollments.map(e => (
                <div key={e.id} style={{
                  display: 'flex', alignItems: 'center', gap: 12,
                  padding: '12px 0', borderBottom: '1px solid var(--gray-100)'
                }}>
                  <div style={{
                    width: 44, height: 44, background: 'var(--primary-light)',
                    borderRadius: 8, display: 'flex', flexDirection: 'column',
                    alignItems: 'center', justifyContent: 'center', flexShrink: 0
                  }}>
                    <span style={{ fontSize: 11, color: 'var(--primary)', fontWeight: 700 }}>
                      {new Date(e.sessionStartDate).toLocaleString('en', { month: 'short' }).toUpperCase()}
                    </span>
                    <span style={{ fontSize: 16, color: 'var(--primary)', fontWeight: 800, lineHeight: 1 }}>
                      {new Date(e.sessionStartDate).getDate()}
                    </span>
                  </div>
                  <div style={{ flex: 1 }}>
                    <div style={{ fontWeight: 500, fontSize: 13.5 }}>{e.courseTitle}</div>
                    <div style={{ fontSize: 12, color: 'var(--gray-400)' }}>
                      {e.sessionLocation || 'Virtual'} •{' '}
                      {new Date(e.sessionStartDate).toLocaleTimeString('en', { hour: '2-digit', minute: '2-digit' })}
                    </div>
                  </div>
                  <span className="badge badge-primary">{e.status}</span>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* Recent Certifications */}
        <div className="card">
          <div className="section-header">
            <h3 className="section-title">🏆 Recent Certifications</h3>
            <a href="/certifications" className="btn btn-secondary btn-sm">View All</a>
          </div>
          {data.recentCertifications.length === 0 ? (
            <div className="empty-state" style={{ padding: 24 }}>
              <div className="empty-icon" style={{ fontSize: 32 }}>🏆</div>
              <div className="empty-title">No certifications yet</div>
              <div className="empty-desc">Complete a course to earn your first certificate</div>
            </div>
          ) : (
            <div>
              {data.recentCertifications.map(cert => (
                <div key={cert.id} style={{
                  display: 'flex', alignItems: 'center', justifyContent: 'space-between',
                  padding: '12px 0', borderBottom: '1px solid var(--gray-100)'
                }}>
                  <div>
                    <div style={{ fontWeight: 500, fontSize: 13.5 }}>{cert.courseTitle}</div>
                    <div style={{ fontSize: 11, color: 'var(--gray-400)', marginTop: 2 }}>
                      Issued {formatDate(cert.issuedDate)}
                      {cert.expiryDate && ` • Expires ${formatDate(cert.expiryDate)}`}
                    </div>
                  </div>
                  <span className={`badge ${cert.status === 'ACTIVE' ? 'badge-success' : 'badge-danger'}`}>
                    {cert.status}
                  </span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* Team Stats */}
      {data.teamStats && (
        <div className="card" style={{ marginTop: 20 }}>
          <div className="section-header">
            <h3 className="section-title">👥 Team Overview</h3>
          </div>
          <div className="stats-grid stats-grid-3">
            <div style={{ textAlign: 'center', padding: 16 }}>
              <div style={{ fontSize: 32, fontWeight: 700 }}>{data.teamStats.teamSize}</div>
              <div style={{ fontSize: 12, color: 'var(--gray-400)', textTransform: 'uppercase', letterSpacing: 0.5 }}>Team Members</div>
            </div>
            <div style={{ textAlign: 'center', padding: 16 }}>
              <div style={{ fontSize: 32, fontWeight: 700, color: 'var(--success)' }}>
                {data.teamStats.teamCompletionRate.toFixed(0)}%
              </div>
              <div style={{ fontSize: 12, color: 'var(--gray-400)', textTransform: 'uppercase', letterSpacing: 0.5 }}>Completion Rate</div>
            </div>
            <div style={{ textAlign: 'center', padding: 16 }}>
              <div style={{ fontSize: 32, fontWeight: 700, color: 'var(--accent)' }}>
                {data.teamStats.teamCertifications}
              </div>
              <div style={{ fontSize: 12, color: 'var(--gray-400)', textTransform: 'uppercase', letterSpacing: 0.5 }}>Certifications</div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default Dashboard;
