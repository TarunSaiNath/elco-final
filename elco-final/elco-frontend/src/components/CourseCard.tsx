import React, { useState } from 'react';
import { Course } from '../types';
import { enrollmentApi } from '../api/enrollmentApi';
import { sessionApi } from '../api/sessionApi';
import { CourseSession } from '../types';

interface CourseCardProps {
  course: Course;
  onEnroll?: (course: Course) => void;
}

// ── US01 helpers ──────────────────────────────────────────────────────────────
const MODALITY_ICON: Record<string, string> = {
  SELF_PACED: '🖥',
  ILT: '🏫',
  VILT: '🌐',
};

const MODALITY_LABEL: Record<string, string> = {
  SELF_PACED: 'Self-Paced',
  ILT: 'ILT',
  VILT: 'VILT',
};

const LEVEL_COLOR: Record<string, string> = {
  BEGINNER: '#e8f8f0',
  INTERMEDIATE: '#fff3cd',
  ADVANCED: '#fdeaea',
};

const LEVEL_TEXT_COLOR: Record<string, string> = {
  BEGINNER: '#0f6e56',
  INTERMEDIATE: '#854f0b',
  ADVANCED: '#791f1f',
};

function StarRating({ rating, count }: { rating?: number; count?: number }) {
  if (!rating) return null;
  const full = Math.floor(rating);
  const half = rating - full >= 0.5;
  return (
    <span style={{ fontSize: 12, color: '#BA7517', display: 'inline-flex', alignItems: 'center', gap: 3 }}>
      {'★'.repeat(full)}{'☆'.repeat(5 - full - (half ? 1 : 0))}{half ? '½' : ''}
      <span style={{ color: 'var(--gray-400)', fontWeight: 400 }}>
        {rating.toFixed(1)}{count != null ? ` (${count})` : ''}
      </span>
    </span>
  );
}
// ─────────────────────────────────────────────────────────────────────────────

const CourseCard: React.FC<CourseCardProps> = ({ course, onEnroll }) => {
  const [enrolling, setEnrolling] = useState(false);
  const [message, setMessage] = useState<{ type: 'success' | 'error'; text: string } | null>(null);
  const [sessions, setSessions] = useState<CourseSession[]>([]);
  const [showSessions, setShowSessions] = useState(false);

  const loadSessions = async () => {
    if (showSessions) { setShowSessions(false); return; }
    try {
      const res = await sessionApi.getUpcomingByCourse(course.id);
      if (res.success) setSessions(res.data);
      setShowSessions(true);
    } catch { setSessions([]); setShowSessions(true); }
  };

  const handleEnroll = async (sessionId: number) => {
    setEnrolling(true);
    setMessage(null);
    try {
      const res = await enrollmentApi.enroll(sessionId);
      if (res.success) {
        const status = res.data?.status;
        if (status === 'WAITLISTED') {
          setMessage({ type: 'success', text: `Added to waitlist (pos ${res.data.waitlistPosition})` });
        } else {
          setMessage({ type: 'success', text: 'Successfully enrolled!' });
        }
        if (onEnroll) onEnroll(course);
      }
    } catch (err: any) {
      setMessage({ type: 'error', text: err.response?.data?.error || 'Enrollment failed' });
    } finally {
      setEnrolling(false);
    }
  };

  const formatDate = (dateStr: string) =>
    new Date(dateStr).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });

  const formatPrice = (cost: number) =>
    cost === 0 ? 'Free' : `$${cost.toFixed(2)}`;

  return (
    <div className="course-card">
      <div className="course-card-header">
        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', alignItems: 'center' }}>
          <span className="course-category">{course.category}</span>

          {/* US01: modality badge */}
          {course.modality && (
            <span style={{
              fontSize: 10, fontWeight: 600, padding: '2px 7px',
              background: 'var(--gray-100)', color: 'var(--gray-600)',
              borderRadius: 100
            }}>
              {MODALITY_ICON[course.modality]} {MODALITY_LABEL[course.modality] ?? course.modality}
            </span>
          )}

          {/* US01: level badge */}
          {course.level && (
            <span style={{
              fontSize: 10, fontWeight: 600, padding: '2px 7px', borderRadius: 100,
              background: LEVEL_COLOR[course.level] ?? '#f0f0f0',
              color: LEVEL_TEXT_COLOR[course.level] ?? '#333',
            }}>
              {course.level}
            </span>
          )}

          {/* US01: certification badge */}
          {course.hasCertification && (
            <span style={{
              fontSize: 10, fontWeight: 600, padding: '2px 7px', borderRadius: 100,
              background: '#e8f1fb', color: '#0c447c'
            }}>
              🏆 Cert
            </span>
          )}

          {course.mandatory && (
            <span className="tag-mandatory" style={{ marginLeft: 2 }}>Mandatory</span>
          )}
        </div>

        <h3 className="course-title">{course.title}</h3>

        {/* US01: star rating row */}
        <StarRating rating={course.rating} count={course.ratingCount} />
      </div>

      <div className="course-card-body">
        <p className="course-desc">{course.description}</p>

        {/* US01: prerequisites */}
        {course.prerequisites && (
          <div style={{
            fontSize: 11, color: 'var(--gray-500)', background: 'var(--gray-50)',
            border: '1px solid var(--gray-200)', borderRadius: 6,
            padding: '5px 9px', marginBottom: 10
          }}>
            <strong>Prerequisites:</strong> {course.prerequisites}
          </div>
        )}

        <div className="course-meta">
          <span className="meta-item">⏱ {course.durationHours}h</span>
          {course.instructorName && (
            <span className="meta-item">👤 {course.instructorName}</span>
          )}
          <span className="meta-item">📦 v{course.version}</span>
        </div>

        {/* US01: next session date for ILT/VILT */}
        {course.nextSessionDate && (course.modality === 'ILT' || course.modality === 'VILT') && (
          <div style={{
            fontSize: 12, color: 'var(--primary)', fontWeight: 500, marginTop: 6
          }}>
            📅 Next session: {formatDate(course.nextSessionDate)}
          </div>
        )}

        {course.skillsTaught && course.skillsTaught.length > 0 && (
          <div className="course-skills">
            {course.skillsTaught.slice(0, 3).map(s => (
              <span key={s} className="skill-tag">{s}</span>
            ))}
            {course.skillsTaught.length > 3 && (
              <span className="skill-tag">+{course.skillsTaught.length - 3}</span>
            )}
          </div>
        )}

        {message && (
          <div className={`alert alert-${message.type === 'success' ? 'success' : 'danger'}`}
               style={{ marginTop: 10, marginBottom: 0 }}>
            {message.text}
          </div>
        )}

        {showSessions && (
          <div style={{ marginTop: 14 }}>
            {sessions.length === 0 ? (
              <p style={{ fontSize: 12, color: 'var(--gray-400)' }}>No upcoming sessions</p>
            ) : (
              sessions.map(session => (
                <div key={session.id} style={{
                  display: 'flex', justifyContent: 'space-between', alignItems: 'center',
                  padding: '8px 10px', background: 'var(--gray-50)',
                  borderRadius: 'var(--radius)', marginBottom: 6,
                  border: '1px solid var(--gray-200)'
                }}>
                  <div>
                    <div style={{ fontSize: 12, fontWeight: 500 }}>{formatDate(session.startDate)}</div>
                    <div style={{ fontSize: 11, color: 'var(--gray-400)' }}>
                      {session.virtual ? '🌐 Virtual' : `📍 ${session.location}`} •
                      {' '}{session.availableSeats} seats left
                    </div>
                  </div>
                  <button
                    className="btn btn-primary btn-sm"
                    onClick={() => handleEnroll(session.id)}
                    disabled={enrolling}
                  >
                    {enrolling ? '...' : session.availableSeats > 0 ? 'Enroll' : 'Join Waitlist'}
                  </button>
                </div>
              ))
            )}
          </div>
        )}
      </div>

      <div className="course-card-footer">
        <span className={`course-price ${course.cost === 0 ? 'free' : ''}`}>
          {formatPrice(course.cost)}
        </span>
        <button className="btn btn-outline btn-sm" onClick={loadSessions}>
          {showSessions ? 'Hide Sessions' : 'View Sessions'}
        </button>
      </div>
    </div>
  );
};

export default CourseCard;
