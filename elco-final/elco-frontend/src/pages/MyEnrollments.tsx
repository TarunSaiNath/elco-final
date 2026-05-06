import React, { useEffect, useState } from 'react';
import { enrollmentApi } from '../api/enrollmentApi';
import { Enrollment, EnrollmentStatus } from '../types';

const statusColors: Record<EnrollmentStatus, string> = {
  ENROLLED: 'badge-primary',
  WAITLISTED: 'badge-warning',
  COMPLETED: 'badge-success',
  CANCELLED: 'badge-secondary',
  NO_SHOW: 'badge-danger',
};

const MyEnrollments: React.FC = () => {
  const [enrollments, setEnrollments] = useState<Enrollment[]>([]);
  const [loading, setLoading] = useState(true);
  const [filter, setFilter] = useState<string>('ALL');
  const [cancelling, setCancelling] = useState<number | null>(null);
  const [message, setMessage] = useState<{ type: string; text: string } | null>(null);

  useEffect(() => {
    enrollmentApi.getMyEnrollments()
      .then(res => { if (res.success) setEnrollments(res.data.content); })
      .finally(() => setLoading(false));
  }, []);

  const handleCancel = async (id: number) => {
    if (!window.confirm('Cancel this enrollment?')) return;
    setCancelling(id);
    try {
      const res = await enrollmentApi.cancel(id);
      if (res.success) {
        setEnrollments(prev => prev.map(e => e.id === id ? { ...e, status: 'CANCELLED' } : e));
        setMessage({ type: 'success', text: 'Enrollment cancelled successfully.' });
      }
    } catch (err: any) {
      setMessage({ type: 'danger', text: err.response?.data?.error || 'Failed to cancel' });
    } finally {
      setCancelling(null);
    }
  };

  const filtered = filter === 'ALL' ? enrollments : enrollments.filter(e => e.status === filter);

  const formatDate = (d: string) => new Date(d).toLocaleDateString('en-US', {
    month: 'short', day: 'numeric', year: 'numeric'
  });

  if (loading) return (
    <div className="loading-container"><div className="spinner"></div></div>
  );

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">My Enrollments</h1>
          <p className="page-subtitle">{enrollments.length} total enrollment{enrollments.length !== 1 ? 's' : ''}</p>
        </div>
        <a href="/courses" className="btn btn-primary">+ Browse Courses</a>
      </div>

      {message && (
        <div className={`alert alert-${message.type}`} style={{ marginBottom: 16 }}>
          {message.text}
        </div>
      )}

      <div style={{ display: 'flex', gap: 8, marginBottom: 20 }}>
        {['ALL', 'ENROLLED', 'WAITLISTED', 'COMPLETED', 'CANCELLED'].map(s => (
          <button
            key={s}
            className={`btn btn-sm ${filter === s ? 'btn-primary' : 'btn-secondary'}`}
            onClick={() => setFilter(s)}
          >
            {s} {s === 'ALL' ? `(${enrollments.length})` : `(${enrollments.filter(e => e.status === s).length})`}
          </button>
        ))}
      </div>

      {filtered.length === 0 ? (
        <div className="empty-state">
          <div className="empty-icon">📝</div>
          <div className="empty-title">No enrollments found</div>
          <div className="empty-desc">
            <a href="/courses">Browse the course catalog →</a>
          </div>
        </div>
      ) : (
        <div className="card" style={{ padding: 0 }}>
          <div className="table-wrapper">
            <table>
              <thead>
                <tr>
                  <th>Course</th>
                  <th>Session Date</th>
                  <th>Location</th>
                  <th>Status</th>
                  <th>Score</th>
                  <th>Enrolled On</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map(e => (
                  <tr key={e.id}>
                    <td>
                      <strong>{e.courseTitle}</strong>
                      {e.waitlistPosition && e.status === 'WAITLISTED' && (
                        <div style={{ fontSize: 11, color: 'var(--warning)' }}>
                          Waitlist Position: #{e.waitlistPosition}
                        </div>
                      )}
                    </td>
                    <td style={{ whiteSpace: 'nowrap' }}>{formatDate(e.sessionStartDate)}</td>
                    <td>{e.sessionLocation || 'Virtual'}</td>
                    <td>
                      <span className={`badge ${statusColors[e.status]}`}>{e.status}</span>
                    </td>
                    <td>
                      {e.completionScore != null ? (
                        <span style={{ fontWeight: 600, color: e.completionScore >= 70 ? 'var(--success)' : 'var(--danger)' }}>
                          {e.completionScore}%
                        </span>
                      ) : '—'}
                    </td>
                    <td style={{ whiteSpace: 'nowrap' }}>{formatDate(e.enrolledAt)}</td>
                    <td>
                      {e.status === 'ENROLLED' && (
                        <button
                          className="btn btn-danger btn-sm"
                          onClick={() => handleCancel(e.id)}
                          disabled={cancelling === e.id}
                        >
                          {cancelling === e.id ? '...' : 'Cancel'}
                        </button>
                      )}
                      {e.status === 'COMPLETED' && (
                        <a href="/certifications" className="btn btn-success btn-sm">View Cert</a>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
};

export default MyEnrollments;
