import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

const Login: React.FC = () => {
  const [form, setForm] = useState({ usernameOrEmail: '', password: '' });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const { login } = useAuth();
  const navigate = useNavigate();

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      await login(form);
      navigate('/dashboard');
    } catch (err: any) {
      setError(err.response?.data?.error || err.message || 'Login failed. Please check your credentials.');
    } finally {
      setLoading(false);
    }
  };

  const fillDemo = (username: string, password: string) => {
    setForm({ usernameOrEmail: username, password });
  };

  return (
    <div className="login-page">
      <div className="login-left">
        <div className="login-brand">
          <h1>ELCO</h1>
          <h2>Enterprise Learning Orchestrator</h2>
        </div>

        <div className="login-features">
          {[
            { icon: '📚', title: 'Smart Course Discovery', desc: 'Find and enroll in courses tailored to your role and goals' },
            { icon: '🏆', title: 'Certification Tracking', desc: 'Track and manage your professional certifications' },
            { icon: '📈', title: 'Skill Gap Analysis', desc: 'Identify and close skill gaps with personalized recommendations' },
            { icon: '👥', title: 'Team Learning Dashboard', desc: 'Monitor your team\'s learning progress and compliance' },
          ].map(f => (
            <div className="login-feature" key={f.title}>
              <div className="feature-icon">{f.icon}</div>
              <div className="feature-text">
                <h4>{f.title}</h4>
                <p>{f.desc}</p>
              </div>
            </div>
          ))}
        </div>
      </div>

      <div className="login-right">
        <div className="login-form-container">
          <h2>Welcome back</h2>
          <p>Sign in to your ELCO account</p>

          <div className="demo-creds">
            <h4>Quick Demo Login</h4>
            {[
              { label: 'Admin', u: 'admin', p: 'admin123' },
              { label: 'Learner', u: 'learner1', p: 'learner123' },
              { label: 'Instructor', u: 'instructor1', p: 'instructor123' },
            ].map(c => (
              <div className="demo-cred" key={c.label}
                   style={{ cursor: 'pointer' }}
                   onClick={() => fillDemo(c.u, c.p)}>
                <span>{c.label}:</span>
                <div style={{ display: 'flex', gap: 6 }}>
                  <code>{c.u}</code>
                  <code>{c.p}</code>
                </div>
              </div>
            ))}
            <p style={{ fontSize: 11, color: 'var(--gray-400)', marginTop: 6 }}>
              Click a row to auto-fill credentials
            </p>
          </div>

          {error && <div className="alert alert-danger">{error}</div>}

          <form onSubmit={handleSubmit}>
            <div className="form-group">
              <label className="form-label">Username or Email</label>
              <input
                type="text"
                className="form-control"
                placeholder="Enter username or email"
                value={form.usernameOrEmail}
                onChange={e => setForm(f => ({ ...f, usernameOrEmail: e.target.value }))}
                required
                autoFocus
              />
            </div>

            <div className="form-group">
              <label className="form-label">Password</label>
              <input
                type="password"
                className="form-control"
                placeholder="Enter password"
                value={form.password}
                onChange={e => setForm(f => ({ ...f, password: e.target.value }))}
                required
              />
            </div>

            <button
              type="submit"
              className="btn btn-primary btn-lg"
              style={{ width: '100%', marginTop: 8 }}
              disabled={loading}
            >
              {loading ? 'Signing in...' : 'Sign In'}
            </button>
          </form>
        </div>
      </div>
    </div>
  );
};

export default Login;
