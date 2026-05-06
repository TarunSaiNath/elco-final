import React from 'react';
import { NavLink } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

const NavItem: React.FC<{ to: string; icon: string; label: string }> = ({ to, icon, label }) => (
  <NavLink to={to} className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}>
    <span className="nav-icon">{icon}</span>
    <span>{label}</span>
  </NavLink>
);

const Sidebar: React.FC = () => {
  const { user, logout, isAdmin, isInstructor } = useAuth();

  const isManager    = () => user?.roles.includes('ROLE_MANAGER') ?? false;

  const roleBadge = () => {
    if (!user) return '';
    if (user.roles.includes('ROLE_ADMIN'))      return 'Administrator';
    if (user.roles.includes('ROLE_COMPLIANCE')) return 'Compliance Officer';
    if (user.roles.includes('ROLE_INSTRUCTOR')) return 'Instructor';
    if (user.roles.includes('ROLE_MANAGER'))    return 'Manager';
    return 'Learner';
  };

  return (
    <aside className="sidebar">
      <div className="sidebar-logo">
        <h1>ELCO</h1>
        <p>Enterprise Learning</p>
      </div>

      <nav className="sidebar-nav">
        <div className="nav-section-title">Overview</div>
        <NavItem to="/dashboard"      icon="📊" label="Dashboard" />
        <NavItem to="/courses"        icon="📚" label="Course Catalog" />
        <NavItem to="/my-enrollments" icon="📝" label="My Enrollments" />

        <div className="nav-section-title">Learning</div>
        <NavItem to="/learning-paths" icon="🗺️" label="Learning Paths" />
        <NavItem to="/certifications" icon="🏆" label="Certifications" />
        <NavItem to="/skill-gap"      icon="📈" label="Skill Gap" />
        <NavItem to="/assessments"    icon="📝" label="Assessments" />

        {/* US10: Team Skills Dashboard — visible to managers and admins */}
        {(isManager() || isAdmin()) && (
          <NavItem to="/team-skills" icon="🗺️" label="Team Skills" />
        )}

        {(isInstructor() || isAdmin()) && (
          <>
            <div className="nav-section-title">Content</div>
            <NavItem to="/course-management" icon="✏️" label="Course Management" />
            <NavItem to="/sessions"          icon="🎓" label="Sessions" />
          </>
        )}

        <div className="nav-section-title">Compliance & Privacy</div>
        <NavItem to="/compliance"    icon="🛡️" label="Compliance" />
        <NavItem to="/privacy"       icon="🔐" label="Data & Privacy" />
        <NavItem to="/accessibility" icon="♿" label="Accessibility" />

        {isAdmin() && (
          <>
            <div className="nav-section-title">Admin</div>
            <NavItem to="/kpi"   icon="📉" label="KPI & Reports" />
            <NavItem to="/audit" icon="🔍" label="Audit Logs" />
          </>
        )}

        <div className="nav-section-title">Support</div>
        <NavItem to="/support" icon="🎫" label="Support Cases" />
      </nav>

      <div className="sidebar-user">
        <div className="user-info">
          <div className="user-name">{user?.fullName || user?.username}</div>
          <div className="user-role">{roleBadge()}</div>
        </div>
        <button className="btn btn-secondary btn-sm" style={{ width: '100%' }} onClick={logout}>
          Sign Out
        </button>
      </div>
    </aside>
  );
};

export default Sidebar;
