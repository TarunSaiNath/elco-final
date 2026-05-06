import React, { useEffect, useState } from 'react';
import axiosInstance from '../api/axiosConfig';
import { LearningPath, LearningPathApprovalStatus } from '../types';
import { useAuth } from '../context/AuthContext';

// ── US03 helpers ──────────────────────────────────────────────────────────────
const APPROVAL_COLOR: Record<LearningPathApprovalStatus, string> = {
  DRAFT: '#888',
  PENDING_REVIEW: '#BA7517',
  APPROVED: '#1D9E75',
  REJECTED: '#E24B4A',
};

const APPROVAL_BG: Record<LearningPathApprovalStatus, string> = {
  DRAFT: '#f0f0f0',
  PENDING_REVIEW: '#FAEEDA',
  APPROVED: '#E1F5EE',
  REJECTED: '#FCEBEB',
};

function ApprovalBadge({ status }: { status?: LearningPathApprovalStatus }) {
  if (!status) return null;
  return (
    <span style={{
      fontSize: 10, fontWeight: 600, padding: '2px 8px', borderRadius: 100,
      background: APPROVAL_BG[status] ?? '#f0f0f0',
      color: APPROVAL_COLOR[status] ?? '#333',
    }}>
      {status.replace('_', ' ')}
    </span>
  );
}

function ProgressBar({ pct, completedItems, total, deadline }: {
  pct?: number; completedItems?: number; total: number; deadline?: string;
}) {
  const percent = pct ?? 0;
  const isComplete = percent >= 100;
  const daysLeft = deadline
    ? Math.ceil((new Date(deadline).getTime() - Date.now()) / 86400000)
    : null;

  return (
    <div style={{ marginTop: 12 }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 12, marginBottom: 4 }}>
        <span style={{ color: 'var(--gray-500)' }}>
          {completedItems ?? 0} / {total} items completed
        </span>
        <span style={{ fontWeight: 600, color: isComplete ? 'var(--success)' : 'var(--primary)' }}>
          {percent.toFixed(0)}%
        </span>
      </div>
      <div style={{ background: 'var(--gray-100)', borderRadius: 100, height: 6, overflow: 'hidden' }}>
        <div style={{
          height: '100%', borderRadius: 100,
          background: isComplete ? 'var(--success)' : 'var(--primary)',
          width: `${Math.min(percent, 100)}%`,
          transition: 'width 0.4s ease'
        }} />
      </div>
      {daysLeft !== null && (
        <div style={{
          fontSize: 11, marginTop: 5,
          color: daysLeft <= 7 ? 'var(--danger)' : daysLeft <= 30 ? 'var(--warning)' : 'var(--gray-400)'
        }}>
          {daysLeft > 0 ? `⏰ ${daysLeft} day${daysLeft !== 1 ? 's' : ''} until deadline` : '⚠️ Deadline passed'}
        </div>
      )}
    </div>
  );
}
// ─────────────────────────────────────────────────────────────────────────────

const LearningPaths: React.FC = () => {
  const { user } = useAuth();
  const isManager = user?.roles?.some(r => r === 'ROLE_ADMIN' || r === 'ROLE_MANAGER') ?? false;

  const [paths, setPaths] = useState<LearningPath[]>([]);
  const [recommendedPaths, setRecommendedPaths] = useState<LearningPath[]>([]);
  const [loading, setLoading] = useState(true);
  const [actionLoading, setActionLoading] = useState<number | null>(null);
  const [actionMessage, setActionMessage] = useState<{ id: number; text: string; type: 'success' | 'error' } | null>(null);

  const loadData = () => {
    setLoading(true);
    Promise.allSettled([
      axiosInstance.get('/learning-paths'),
      axiosInstance.get('/learning-paths/recommended'),
    ])
      .then(([allRes, recommendedRes]) => {
        if (allRes.status === 'fulfilled' && allRes.value.data.success) {
          // US03: API now returns a list (not paged) with completion data
          const data = allRes.value.data.data;
          setPaths(Array.isArray(data) ? data : data.content ?? []);
        }
        if (recommendedRes.status === 'fulfilled' && recommendedRes.value.data.success) {
          setRecommendedPaths(recommendedRes.value.data.data);
        }
      })
      .finally(() => setLoading(false));
  };

  useEffect(() => { loadData(); }, []);

  // ── US03: approval workflow actions ────────────────────────────────────
  const doAction = async (pathId: number, action: 'submit' | 'approve' | 'reject') => {
    setActionLoading(pathId);
    setActionMessage(null);
    try {
      const res = await axiosInstance.post(`/learning-paths/${pathId}/${action}`);
      if (res.data.success) {
        setActionMessage({ id: pathId, text: res.data.message ?? 'Done', type: 'success' });
        loadData();
      }
    } catch (err: any) {
      setActionMessage({
        id: pathId,
        text: err.response?.data?.error ?? 'Action failed',
        type: 'error'
      });
    } finally {
      setActionLoading(null);
    }
  };
  // ─────────────────────────────────────────────────────────────────────────

  if (loading) return (
    <div className="loading-container"><div className="spinner"></div></div>
  );

  const renderPathCard = (path: LearningPath, isRecommended = false) => (
    <div
      key={path.id}
      className="card"
      style={{ borderColor: isRecommended ? 'var(--primary)' : undefined }}
    >
      {/* Header */}
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: 12 }}>
        <div style={{ flex: 1 }}>
          <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', alignItems: 'center', marginBottom: 6 }}>
            {path.targetRole && <span className="badge badge-primary">{path.targetRole}</span>}
            {/* US03: approval badge */}
            <ApprovalBadge status={path.approvalStatus as LearningPathApprovalStatus} />
            {/* US03: version indicator */}
            {path.pathVersion && path.pathVersion > 1 && (
              <span style={{ fontSize: 10, color: 'var(--gray-400)' }}>v{path.pathVersion}</span>
            )}
          </div>
          <h3 style={{ fontSize: 17, marginBottom: 0 }}>{path.name}</h3>
        </div>
        {path.estimatedHours && (
          <div style={{ textAlign: 'right', flexShrink: 0, marginLeft: 12 }}>
            <div style={{ fontSize: 22, fontWeight: 700 }}>{path.estimatedHours}h</div>
            <div style={{ fontSize: 11, color: 'var(--gray-400)' }}>DURATION</div>
          </div>
        )}
      </div>

      {path.description && (
        <p style={{ fontSize: 13, color: 'var(--gray-500)', marginBottom: 12, lineHeight: 1.5 }}>
          {path.description}
        </p>
      )}

      {/* US03: Progress bar with deadline */}
      <ProgressBar
        pct={path.completionPercentage}
        completedItems={path.completedItemCount}
        total={path.items.length}
        deadline={path.deadline}
      />

      {/* Course list */}
      {path.items.length > 0 && (
        <div style={{ borderTop: '1px solid var(--gray-100)', paddingTop: 14, marginTop: 14 }}>
          <div style={{ fontSize: 12, fontWeight: 600, color: 'var(--gray-600)', marginBottom: 10, textTransform: 'uppercase', letterSpacing: 0.5 }}>
            {path.items.length} Courses
          </div>
          {path.items.map((item, idx) => (
            <div key={item.id} style={{
              display: 'flex', alignItems: 'center', gap: 10,
              padding: '8px 0',
              borderBottom: idx < path.items.length - 1 ? '1px solid var(--gray-100)' : 'none'
            }}>
              <div style={{
                width: 24, height: 24, borderRadius: '50%',
                background: 'var(--primary)', color: 'white',
                display: 'flex', alignItems: 'center', justifyContent: 'center',
                fontSize: 11, fontWeight: 700, flexShrink: 0
              }}>
                {item.orderIndex}
              </div>
              <div style={{ flex: 1 }}>
                <div style={{ fontSize: 13, fontWeight: 500 }}>{item.course.title}</div>
                <div style={{ fontSize: 11, color: 'var(--gray-400)' }}>
                  {item.course.durationHours}h • {item.course.category}
                  {item.course.modality && ` • ${item.course.modality.replace('_', '-')}`}
                </div>
              </div>
              {item.mandatory && (
                <span className="badge badge-danger" style={{ fontSize: 10 }}>Required</span>
              )}
            </div>
          ))}
        </div>
      )}

      {/* Footer */}
      <div style={{ marginTop: 14, display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 8 }}>
        {path.createdByName && (
          <span style={{ fontSize: 11, color: 'var(--gray-400)' }}>
            By {path.createdByName}
            {path.approvedByName && ` · Approved by ${path.approvedByName}`}
          </span>
        )}

        {/* US03: manager approval action buttons */}
        {isManager && (
          <div style={{ display: 'flex', gap: 6 }}>
            {path.approvalStatus === 'DRAFT' && (
              <button
                className="btn btn-primary btn-sm"
                disabled={actionLoading === path.id}
                onClick={() => doAction(path.id, 'submit')}
              >
                Submit for Review
              </button>
            )}
            {path.approvalStatus === 'PENDING_REVIEW' && (
              <>
                <button
                  className="btn btn-sm"
                  style={{ background: 'var(--success)', color: '#fff', border: 'none' }}
                  disabled={actionLoading === path.id}
                  onClick={() => doAction(path.id, 'approve')}
                >
                  Approve
                </button>
                <button
                  className="btn btn-sm"
                  style={{ background: 'var(--danger)', color: '#fff', border: 'none' }}
                  disabled={actionLoading === path.id}
                  onClick={() => doAction(path.id, 'reject')}
                >
                  Reject
                </button>
              </>
            )}
          </div>
        )}
      </div>

      {/* Inline action feedback */}
      {actionMessage?.id === path.id && (
        <div className={`alert alert-${actionMessage.type === 'success' ? 'success' : 'danger'}`}
             style={{ marginTop: 10, marginBottom: 0 }}>
          {actionMessage.text}
        </div>
      )}
    </div>
  );

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Learning Paths</h1>
          <p className="page-subtitle">Curated journeys based on your role and skill gaps</p>
        </div>
      </div>

      {/* Recommended section */}
      {recommendedPaths.length > 0 && (
        <>
          <h3 style={{ marginBottom: 14, fontSize: 14, color: 'var(--gray-500)', textTransform: 'uppercase', letterSpacing: 0.5 }}>
            Recommended For Your Skill Gaps
          </h3>
          <div className="content-grid" style={{ gridTemplateColumns: 'repeat(auto-fill, minmax(380px, 1fr))', marginBottom: 28 }}>
            {recommendedPaths.map(path => renderPathCard(path, true))}
          </div>
        </>
      )}

      {/* All paths */}
      <h3 style={{ marginBottom: 14, fontSize: 14, color: 'var(--gray-500)', textTransform: 'uppercase', letterSpacing: 0.5 }}>
        All Learning Paths
      </h3>

      {paths.length === 0 ? (
        <div className="empty-state">
          <div className="empty-icon">🗺️</div>
          <div className="empty-title">No learning paths available</div>
        </div>
      ) : (
        <div className="content-grid" style={{ gridTemplateColumns: 'repeat(auto-fill, minmax(380px, 1fr))' }}>
          {paths.map(path => renderPathCard(path))}
        </div>
      )}
    </div>
  );
};

export default LearningPaths;
