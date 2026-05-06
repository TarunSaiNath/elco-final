import React, { useEffect, useState } from 'react';
import { skillApi } from '../api/skillApi';
import { SkillGap, Skill } from '../types';
import CourseCard from '../components/CourseCard';

const SkillGapPage: React.FC = () => {
  const [gap, setGap] = useState<SkillGap | null>(null);
  const [loading, setLoading] = useState(true);
  const [tab, setTab] = useState<'missing' | 'acquired' | 'partial' | 'courses'>('missing');

  useEffect(() => {
    skillApi.getMyGap()
      .then(res => { if (res.success) setGap(res.data); })
      .finally(() => setLoading(false));
  }, []);

  if (loading) return (
    <div className="loading-container"><div className="spinner"></div></div>
  );

  if (!gap) return <div className="alert alert-danger">Failed to load skill gap analysis</div>;

  const profColor: Record<string, string> = {
    BEGINNER: '#e8f8f0',
    INTERMEDIATE: '#fff3cd',
    ADVANCED: '#d1ecf1',
    EXPERT: '#e8f1fb',
  };

  const SkillBadge: React.FC<{ skill: Skill; showRequired?: boolean }> = ({ skill, showRequired }) => (
    <div style={{
      display: 'flex', alignItems: 'center', justifyContent: 'space-between',
      padding: '10px 14px', background: 'var(--gray-50)',
      borderRadius: 8, border: '1px solid var(--gray-200)', marginBottom: 8
    }}>
      <div>
        <div style={{ fontWeight: 500, fontSize: 13.5 }}>{skill.name}</div>
        <div style={{ fontSize: 11, color: 'var(--gray-400)' }}>{skill.category}</div>
      </div>
      <div style={{ display: 'flex', gap: 6 }}>
        {skill.userProficiency && (
          <span style={{
            background: profColor[skill.userProficiency] || '#f0f0f0',
            padding: '2px 8px', borderRadius: 100, fontSize: 11, fontWeight: 600
          }}>
            {skill.userProficiency}
          </span>
        )}
        {showRequired && skill.requiredLevel && (
          <span style={{
            background: '#fdeaea', color: '#c0392b',
            padding: '2px 8px', borderRadius: 100, fontSize: 11, fontWeight: 600
          }}>
            Req: {skill.requiredLevel}
          </span>
        )}
      </div>
    </div>
  );

  return (
    <div>
      <div className="page-header">
        <div>
          <h1 className="page-title">Skill Gap Analysis</h1>
          <p className="page-subtitle">{gap.jobTitle} — {gap.userName}</p>
        </div>
      </div>

      {/* Summary Stats */}
      <div className="stats-grid stats-grid-4" style={{ marginBottom: 28 }}>
        <div className="stat-card">
          <div className="stat-icon green">✅</div>
          <div>
            <div className="stat-value">{gap.totalAcquired}</div>
            <div className="stat-label">Skills Acquired</div>
          </div>
        </div>
        <div className="stat-card">
          <div className="stat-icon red">❌</div>
          <div>
            <div className="stat-value">{gap.missingSkills.length}</div>
            <div className="stat-label">Skills Missing</div>
          </div>
        </div>
        <div className="stat-card">
          <div className="stat-icon orange">⚠️</div>
          <div>
            <div className="stat-value">{gap.partialSkills.length}</div>
            <div className="stat-label">Partial Skills</div>
          </div>
        </div>
        <div className="stat-card">
          <div className="stat-icon blue">📊</div>
          <div>
            <div className="stat-value">{gap.completionPercentage.toFixed(0)}%</div>
            <div className="stat-label">Profile Complete</div>
          </div>
        </div>
      </div>

      {/* Progress Bar */}
      <div className="card" style={{ marginBottom: 24 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 10 }}>
          <span style={{ fontWeight: 500 }}>Overall Skill Readiness</span>
          <span style={{ fontWeight: 700, color: gap.completionPercentage >= 80 ? 'var(--success)' : 'var(--warning)' }}>
            {gap.completionPercentage.toFixed(1)}%
          </span>
        </div>
        <div className="progress-bar">
          <div
            className="progress-fill"
            style={{ width: `${gap.completionPercentage}%` }}
          />
        </div>
        <div style={{ fontSize: 12, color: 'var(--gray-400)', marginTop: 8 }}>
          {gap.totalAcquired} of {gap.totalRequired} required skills met for <strong>{gap.jobTitle}</strong>
        </div>
      </div>

      {/* Tabs */}
      <div style={{ display: 'flex', gap: 8, marginBottom: 20 }}>
        {([
          { key: 'missing', label: `Missing (${gap.missingSkills.length})` },
          { key: 'partial', label: `Partial (${gap.partialSkills.length})` },
          { key: 'acquired', label: `Acquired (${gap.acquiredSkills.length})` },
          { key: 'courses', label: `Recommended (${gap.recommendedCourses.length})` },
        ] as const).map(t => (
          <button
            key={t.key}
            className={`btn btn-sm ${tab === t.key ? 'btn-primary' : 'btn-secondary'}`}
            onClick={() => setTab(t.key)}
          >
            {t.label}
          </button>
        ))}
      </div>

      {tab === 'missing' && (
        <div className="card">
          <h3 style={{ marginBottom: 16, fontSize: 15 }}>❌ Missing Skills — Need to Develop</h3>
          {gap.missingSkills.length === 0 ? (
            <div className="empty-state" style={{ padding: 24 }}>
              <div>🎉 Great! No missing skills!</div>
            </div>
          ) : (
            gap.missingSkills.map(s => <SkillBadge key={s.id} skill={s} showRequired />)
          )}
        </div>
      )}

      {tab === 'partial' && (
        <div className="card">
          <h3 style={{ marginBottom: 16, fontSize: 15 }}>⚠️ Partial Skills — Needs Improvement</h3>
          {gap.partialSkills.length === 0 ? (
            <div className="empty-state" style={{ padding: 24 }}>
              <div>✅ No partial skills!</div>
            </div>
          ) : (
            gap.partialSkills.map(s => <SkillBadge key={s.id} skill={s} showRequired />)
          )}
        </div>
      )}

      {tab === 'acquired' && (
        <div className="card">
          <h3 style={{ marginBottom: 16, fontSize: 15 }}>✅ Acquired Skills</h3>
          {gap.acquiredSkills.map(s => <SkillBadge key={s.id} skill={s} />)}
        </div>
      )}

      {tab === 'courses' && (
        <div>
          <div className="card" style={{ marginBottom: 20 }}>
            <h3 style={{ fontSize: 15 }}>
              🎯 {gap.recommendedCourses.length} Recommended Courses to Close Your Gap
            </h3>
          </div>
          {gap.recommendedCourses.length === 0 ? (
            <div className="empty-state">
              <div className="empty-icon">🎉</div>
              <div className="empty-title">No gap to fill!</div>
              <div className="empty-desc">You have all required skills for your role</div>
            </div>
          ) : (
            <div className="course-grid">
              {gap.recommendedCourses.map(course => (
                <CourseCard key={course.id} course={course} />
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default SkillGapPage;
