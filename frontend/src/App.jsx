import React from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { AppLayout } from './app/AppLayout';
import { useAuth } from './app/AuthProvider';
import {
  DashboardPage,
  ExportJobsPage,
  GroupDetailPage,
  GroupsPage,
  LoginPage,
  OfferingsPage,
  StatementDetailPage,
  StatementGenerationPage,
  StatementsPage,
  StudentsPage,
  TeachersPage,
  TemplateDetailsPage,
  TemplateNewPage,
  TemplatesPage,
  TemplateVersionBuilderPage,
} from './pages';
import { LoadingState } from './shared/ui';

function ProtectedRoute({ children }) {
  const { isAuthenticated, booting } = useAuth();
  const location = useLocation();

  if (booting) return <LoadingState title="Проверяем сессию преподавателя" />;
  if (!isAuthenticated) return <Navigate to="/login" replace state={{ from: location }} />;
  return children;
}

function PublicOnlyRoute({ children }) {
  const { isAuthenticated, booting } = useAuth();
  if (booting) return <LoadingState title="Загружаем приложение" />;
  if (isAuthenticated) return <Navigate to="/" replace />;
  return children;
}

function App() {
  return (
    <Routes>
      <Route
        path="/login"
        element={
          <PublicOnlyRoute>
            <LoginPage />
          </PublicOnlyRoute>
        }
      />
      <Route
        element={
          <ProtectedRoute>
            <AppLayout />
          </ProtectedRoute>
        }
      >
        <Route path="/" element={<DashboardPage />} />
        <Route path="/academic/students" element={<StudentsPage />} />
        <Route path="/academic/groups" element={<GroupsPage />} />
        <Route path="/academic/groups/:id" element={<GroupDetailPage />} />
        <Route path="/academic/offerings" element={<OfferingsPage />} />
        <Route path="/templates" element={<TemplatesPage />} />
        <Route path="/templates/new" element={<TemplateNewPage />} />
        <Route path="/templates/:templateId" element={<TemplateDetailsPage />} />
        <Route path="/template-versions/:versionId" element={<TemplateVersionBuilderPage />} />
        <Route path="/statements" element={<StatementsPage />} />
        <Route path="/statements/generate" element={<StatementGenerationPage />} />
        <Route path="/statements/:statementId" element={<StatementDetailPage />} />
        <Route path="/exports" element={<ExportJobsPage />} />
        <Route path="/profile" element={<Navigate to="/" replace />} />
        <Route path="/academic/teachers" element={<TeachersPage />} />
        <Route path="/diagnostics" element={<Navigate to="/" replace />} />
        <Route path="/offerings" element={<Navigate to="/academic/offerings" replace />} />
        <Route path="/students" element={<Navigate to="/academic/students" replace />} />
        <Route path="/groups" element={<Navigate to="/academic/groups" replace />} />
        <Route path="/generate/:offeringId" element={<Navigate to="/statements/generate" replace />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export default App;
