import React from 'react';
import { BrowserRouter as Router, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import ProtectedRoute from './components/ProtectedRoute';
import Sidebar from './components/Sidebar';

import Login                from './pages/Login';
import Dashboard            from './pages/Dashboard';
import CourseSearch         from './pages/CourseSearch';
import MyEnrollments        from './pages/MyEnrollments';
import Certifications       from './pages/Certifications';
import SkillGap             from './pages/SkillGap';
import LearningPaths        from './pages/LearningPaths';
import Support              from './pages/Support';
import Sessions             from './pages/Sessions';
import KpiDashboard         from './pages/KpiDashboard';
import AuditLogs            from './pages/AuditLogs';
import CourseManagement     from './pages/CourseManagement';
import Compliance           from './pages/Compliance';
import SurveyPage           from './pages/SurveyPage';
import DataPrivacy          from './pages/DataPrivacy';
import Accessibility        from './pages/Accessibility';
import Assessments          from './pages/Assessments';
import TeamSkillsDashboard  from './pages/TeamSkillsDashboard';  // ← US10

const AppLayout: React.FC<{ children: React.ReactNode }> = ({ children }) => (
  <div className="app-layout">
    <Sidebar />
    <main className="main-content">
      <div className="page-content">{children}</div>
    </main>
  </div>
);

const App: React.FC = () => (
  <AuthProvider>
    <Router>
      <Routes>
        <Route path="/login" element={<Login />} />

        {/* US08 AC3: public survey — no login required */}
        <Route path="/survey/:token" element={<SurveyPage />} />

        <Route path="/dashboard"      element={<ProtectedRoute><AppLayout><Dashboard /></AppLayout></ProtectedRoute>} />
        <Route path="/courses"        element={<ProtectedRoute><AppLayout><CourseSearch /></AppLayout></ProtectedRoute>} />
        <Route path="/my-enrollments" element={<ProtectedRoute><AppLayout><MyEnrollments /></AppLayout></ProtectedRoute>} />
        <Route path="/certifications" element={<ProtectedRoute><AppLayout><Certifications /></AppLayout></ProtectedRoute>} />
        <Route path="/skill-gap"      element={<ProtectedRoute><AppLayout><SkillGap /></AppLayout></ProtectedRoute>} />
        <Route path="/learning-paths" element={<ProtectedRoute><AppLayout><LearningPaths /></AppLayout></ProtectedRoute>} />
        <Route path="/support"        element={<ProtectedRoute><AppLayout><Support /></AppLayout></ProtectedRoute>} />
        <Route path="/sessions"       element={<ProtectedRoute><AppLayout><Sessions /></AppLayout></ProtectedRoute>} />
        <Route path="/compliance"     element={<ProtectedRoute><AppLayout><Compliance /></AppLayout></ProtectedRoute>} />
        <Route path="/privacy"        element={<ProtectedRoute><AppLayout><DataPrivacy /></AppLayout></ProtectedRoute>} />
        <Route path="/accessibility"  element={<ProtectedRoute><AppLayout><Accessibility /></AppLayout></ProtectedRoute>} />
        <Route path="/assessments"    element={<ProtectedRoute><AppLayout><Assessments /></AppLayout></ProtectedRoute>} />

        {/* US10: Team Skills Dashboard — managers and admins */}
        <Route path="/team-skills" element={
          <ProtectedRoute requiredRoles={['ROLE_ADMIN', 'ROLE_MANAGER']}>
            <AppLayout><TeamSkillsDashboard /></AppLayout>
          </ProtectedRoute>
        } />

        {/* Course Management: ADMIN + INSTRUCTOR */}
        <Route path="/course-management" element={
          <ProtectedRoute requiredRoles={['ROLE_ADMIN', 'ROLE_INSTRUCTOR']}>
            <AppLayout><CourseManagement /></AppLayout>
          </ProtectedRoute>
        } />

        {/* Admin-only routes */}
        <Route path="/kpi"   element={<ProtectedRoute requiredRole="ROLE_ADMIN"><AppLayout><KpiDashboard /></AppLayout></ProtectedRoute>} />
        <Route path="/audit" element={<ProtectedRoute requiredRole="ROLE_ADMIN"><AppLayout><AuditLogs /></AppLayout></ProtectedRoute>} />

        <Route path="/"  element={<Navigate to="/dashboard" replace />} />
        <Route path="*"  element={<Navigate to="/dashboard" replace />} />
      </Routes>
    </Router>
  </AuthProvider>
);

export default App;
