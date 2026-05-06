import React from 'react';
import { CourseSession } from '../types';

interface SessionListProps {
  sessions: CourseSession[];
  onEnroll?: (sessionId: number) => void;
  showActions?: boolean;
  onCancel?: (sessionId: number) => void;
  onComplete?: (sessionId: number) => void;
}

const statusBadge: Record<string, string> = {
  SCHEDULED: 'badge-primary',
  IN_PROGRESS: 'badge-warning',
  COMPLETED: 'badge-success',
  CANCELLED: 'badge-danger',
};

const SessionList: React.FC<SessionListProps> = ({
  sessions, onEnroll, showActions, onCancel, onComplete
}) => {
  const formatDateTime = (dateStr: string) =>
    new Date(dateStr).toLocaleString('en-US', {
      month: 'short', day: 'numeric', year: 'numeric',
      hour: '2-digit', minute: '2-digit'
    });

  if (sessions.length === 0) {
    return (
      <div className="empty-state">
        <div className="empty-icon">📅</div>
        <div className="empty-title">No sessions found</div>
        <div className="empty-desc">Check back later for upcoming sessions</div>
      </div>
    );
  }

  return (
    <div className="table-wrapper">
      <table>
        <thead>
          <tr>
            <th>Course</th>
            <th>Instructor</th>
            <th>Start Date</th>
            <th>End Date</th>
            <th>Location</th>
            <th>Seats</th>
            <th>Status</th>
            {(onEnroll || showActions) && <th>Actions</th>}
          </tr>
        </thead>
        <tbody>
          {sessions.map(session => (
            <tr key={session.id}>
              <td>
                <strong>{session.courseTitle}</strong>
              </td>
              <td>{session.instructorName || '—'}</td>
              <td style={{ whiteSpace: 'nowrap' }}>{formatDateTime(session.startDate)}</td>
              <td style={{ whiteSpace: 'nowrap' }}>{formatDateTime(session.endDate)}</td>
              <td>
                {session.virtual ? (
                  <span style={{ color: 'var(--primary)' }}>🌐 Virtual</span>
                ) : session.location || '—'}
              </td>
              <td>
                <span style={{
                  color: session.availableSeats === 0 ? 'var(--danger)' : 'var(--success)',
                  fontWeight: 600
                }}>
                  {session.availableSeats}/{session.capacity}
                </span>
              </td>
              <td>
                <span className={`badge ${statusBadge[session.status] || 'badge-secondary'}`}>
                  {session.status}
                </span>
              </td>
              {(onEnroll || showActions) && (
                <td>
                  <div style={{ display: 'flex', gap: 6 }}>
                    {onEnroll && session.status === 'SCHEDULED' && (
                      <button
                        className="btn btn-primary btn-sm"
                        onClick={() => onEnroll(session.id)}
                      >
                        {session.availableSeats > 0 ? 'Enroll' : 'Waitlist'}
                      </button>
                    )}
                    {showActions && onCancel && session.status === 'SCHEDULED' && (
                      <button
                        className="btn btn-danger btn-sm"
                        onClick={() => onCancel(session.id)}
                      >
                        Cancel
                      </button>
                    )}
                    {showActions && onComplete && session.status === 'IN_PROGRESS' && (
                      <button
                        className="btn btn-success btn-sm"
                        onClick={() => onComplete(session.id)}
                      >
                        Complete
                      </button>
                    )}
                  </div>
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
};

export default SessionList;
