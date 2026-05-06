import React, { useState } from 'react';
import { useParams } from 'react-router-dom';
import { sessionApi } from '../api/sessionApi';

const StarRating: React.FC<{
  label: string;
  value: number;
  onChange: (v: number) => void;
  required?: boolean;
}> = ({ label, value, onChange, required }) => (
  <div style={{ marginBottom: 20 }}>
    <label style={{ display: 'block', fontWeight: 600, marginBottom: 8, fontSize: 15 }}>
      {label} {required && <span style={{ color: 'var(--danger)' }}>*</span>}
    </label>
    <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
      {[1, 2, 3, 4, 5].map(n => (
        <button
          key={n}
          type="button"
          onClick={() => onChange(n)}
          style={{
            fontSize: 32,
            background: 'none',
            border: 'none',
            cursor: 'pointer',
            color: n <= value ? '#f59e0b' : '#d1d5db',
            transition: 'color 0.15s, transform 0.1s',
            transform: n <= value ? 'scale(1.1)' : 'scale(1)',
            lineHeight: 1,
            padding: 2,
          }}
          title={`${n} star${n > 1 ? 's' : ''}`}
        >
          ★
        </button>
      ))}
      {value > 0 && (
        <span style={{ marginLeft: 8, color: 'var(--text-muted)', fontSize: 13, fontWeight: 500 }}>
          {['', 'Poor', 'Fair', 'Good', 'Very Good', 'Excellent'][value]}
        </span>
      )}
    </div>
  </div>
);

const SurveyPage: React.FC = () => {
  // FIX: use useParams() from React Router instead of window.location.pathname
  const { token } = useParams<{ token: string }>();

  const [form, setForm] = useState({
    overallRating: 0,
    contentRating: 0,
    instructorRating: 0,
    paceRating: 0,
    wouldRecommend: undefined as boolean | undefined,
    openFeedback: '',
  });
  const [submitted, setSubmitted] = useState(false);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async () => {
    if (form.overallRating === 0) {
      setError('Please rate your overall experience to continue.');
      return;
    }
    setSubmitting(true);
    setError('');
    try {
      await sessionApi.submitSurvey({
        surveyToken: token!,
        overallRating: form.overallRating,
        contentRating: form.contentRating || undefined,
        instructorRating: form.instructorRating || undefined,
        paceRating: form.paceRating || undefined,
        wouldRecommend: form.wouldRecommend,
        openFeedback: form.openFeedback.trim() || undefined,
      });
      setSubmitted(true);
    } catch (err: any) {
      const msg = err.response?.data?.error || err.response?.data?.message || '';
      if (msg.includes('already')) {
        setError('This survey has already been submitted. Thank you for your participation!');
      } else if (msg.includes('token') || msg.includes('Survey')) {
        setError('This survey link is invalid or has expired. Please contact your L&D team.');
      } else {
        setError('Something went wrong. Please try again or contact support.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  // Success screen
  if (submitted) {
    return (
      <div style={{
        minHeight: '100vh', display: 'flex', alignItems: 'center',
        justifyContent: 'center', background: '#f8fafc', padding: 20
      }}>
        <div style={{
          background: '#fff', borderRadius: 16, padding: '48px 40px',
          maxWidth: 480, width: '100%', textAlign: 'center',
          boxShadow: '0 4px 32px rgba(0,0,0,0.08)'
        }}>
          <div style={{ fontSize: 64, marginBottom: 16 }}>🎉</div>
          <h2 style={{ margin: '0 0 12px', fontSize: 24, color: '#16a34a' }}>
            Thank you for your feedback!
          </h2>
          <p style={{ color: '#6b7280', lineHeight: 1.6, margin: '0 0 24px' }}>
            Your response has been recorded. We use your feedback to continuously improve
            our training sessions.
          </p>
          <div style={{
            background: '#f0fdf4', border: '1px solid #bbf7d0', borderRadius: 8,
            padding: '12px 16px', fontSize: 14, color: '#15803d', marginBottom: 24
          }}>
            ✓ Survey submitted successfully
          </div>
          <a href="/" style={{
            display: 'inline-block', background: '#3b82f6', color: '#fff',
            textDecoration: 'none', padding: '10px 28px', borderRadius: 8,
            fontWeight: 600, fontSize: 14
          }}>
            Back to ELCO Platform
          </a>
        </div>
      </div>
    );
  }

  // Invalid token
  if (!token) {
    return (
      <div style={{
        minHeight: '100vh', display: 'flex', alignItems: 'center',
        justifyContent: 'center', background: '#f8fafc', padding: 20
      }}>
        <div style={{
          background: '#fff', borderRadius: 16, padding: '48px 40px',
          maxWidth: 480, width: '100%', textAlign: 'center',
          boxShadow: '0 4px 32px rgba(0,0,0,0.08)'
        }}>
          <div style={{ fontSize: 48, marginBottom: 16 }}>🔗</div>
          <h2 style={{ margin: '0 0 12px' }}>Invalid Survey Link</h2>
          <p style={{ color: '#6b7280' }}>
            Please use the unique link from your survey invitation email.
          </p>
        </div>
      </div>
    );
  }

  // Main survey form
  return (
    <div style={{ minHeight: '100vh', background: '#f8fafc', padding: '40px 16px' }}>
      <div style={{ maxWidth: 580, margin: '0 auto' }}>

        {/* Header */}
        <div style={{ textAlign: 'center', marginBottom: 28 }}>
          <div style={{ fontSize: 48, marginBottom: 8 }}>⭐</div>
          <h1 style={{ margin: 0, fontSize: 26, color: '#1e293b' }}>Session Feedback</h1>
          <p style={{ color: '#64748b', marginTop: 6, fontSize: 15 }}>
            Help us improve — this takes under 2 minutes
          </p>
        </div>

        <div style={{
          background: '#fff', borderRadius: 16, padding: '32px 36px',
          boxShadow: '0 4px 32px rgba(0,0,0,0.07)'
        }}>

          {error && (
            <div style={{
              background: '#fef2f2', border: '1px solid #fecaca', borderRadius: 8,
              padding: '12px 16px', marginBottom: 24, color: '#dc2626', fontSize: 14
            }}>
              {error}
            </div>
          )}

          <StarRating
            label="Overall Experience"
            value={form.overallRating}
            onChange={v => setForm(f => ({ ...f, overallRating: v }))}
            required
          />

          <div style={{ height: 1, background: '#f1f5f9', margin: '4px 0 20px' }} />

          <StarRating
            label="Content Quality"
            value={form.contentRating}
            onChange={v => setForm(f => ({ ...f, contentRating: v }))}
          />
          <StarRating
            label="Instructor Effectiveness"
            value={form.instructorRating}
            onChange={v => setForm(f => ({ ...f, instructorRating: v }))}
          />
          <StarRating
            label="Pacing & Delivery"
            value={form.paceRating}
            onChange={v => setForm(f => ({ ...f, paceRating: v }))}
          />

          <div style={{ height: 1, background: '#f1f5f9', margin: '4px 0 20px' }} />

          {/* Would recommend */}
          <div style={{ marginBottom: 20 }}>
            <label style={{ display: 'block', fontWeight: 600, marginBottom: 10, fontSize: 15 }}>
              Would you recommend this session to a colleague?
            </label>
            <div style={{ display: 'flex', gap: 12 }}>
              {([true, false] as const).map(val => (
                <button
                  key={String(val)}
                  type="button"
                  onClick={() => setForm(f => ({ ...f, wouldRecommend: val }))}
                  style={{
                    padding: '10px 24px',
                    borderRadius: 8,
                    border: `2px solid ${form.wouldRecommend === val
                      ? (val ? '#16a34a' : '#dc2626')
                      : '#e2e8f0'}`,
                    background: form.wouldRecommend === val
                      ? (val ? '#f0fdf4' : '#fef2f2')
                      : '#fff',
                    color: form.wouldRecommend === val
                      ? (val ? '#16a34a' : '#dc2626')
                      : '#64748b',
                    fontWeight: 600,
                    cursor: 'pointer',
                    fontSize: 15,
                    transition: 'all 0.15s',
                  }}
                >
                  {val ? '👍 Yes' : '👎 No'}
                </button>
              ))}
            </div>
          </div>

          {/* Open feedback */}
          <div style={{ marginBottom: 28 }}>
            <label style={{ display: 'block', fontWeight: 600, marginBottom: 8, fontSize: 15 }}>
              Additional Comments <span style={{ color: '#94a3b8', fontWeight: 400 }}>(optional)</span>
            </label>
            <textarea
              rows={4}
              placeholder="What was most valuable? What could be improved?"
              value={form.openFeedback}
              onChange={e => setForm(f => ({ ...f, openFeedback: e.target.value }))}
              style={{
                width: '100%', padding: '10px 14px', borderRadius: 8,
                border: '1.5px solid #e2e8f0', fontSize: 14, fontFamily: 'inherit',
                resize: 'vertical', outline: 'none', boxSizing: 'border-box',
                transition: 'border-color 0.15s',
              }}
              onFocus={e => (e.target.style.borderColor = '#3b82f6')}
              onBlur={e => (e.target.style.borderColor = '#e2e8f0')}
            />
          </div>

          <button
            onClick={handleSubmit}
            disabled={submitting}
            style={{
              width: '100%', padding: '13px', borderRadius: 8, border: 'none',
              background: submitting ? '#94a3b8' : '#3b82f6',
              color: '#fff', fontWeight: 700, fontSize: 16, cursor: submitting ? 'not-allowed' : 'pointer',
              transition: 'background 0.15s',
            }}
          >
            {submitting ? '⏳ Submitting...' : '📤 Submit Feedback'}
          </button>

          <p style={{ textAlign: 'center', color: '#94a3b8', fontSize: 12, marginTop: 12, marginBottom: 0 }}>
            Your response is confidential and helps improve future sessions.
          </p>
        </div>
      </div>
    </div>
  );
};

export default SurveyPage;
