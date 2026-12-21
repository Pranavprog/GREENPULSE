import React from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import { Layout } from './components/Layout';
import { LoginRegisterPage } from './pages/LoginRegisterPage';
import { CommandCenterPage } from './pages/CommandCenterPage';
import { PipelineMonitorPage } from './pages/PipelineMonitorPage';
import { DockerIntelligencePage } from './pages/DockerIntelligencePage';
import { CarbonAnalyticsPage } from './pages/CarbonAnalyticsPage';
import { OptimizationCenterPage } from './pages/OptimizationCenterPage';
import { DeploymentManagerPage } from './pages/DeploymentManagerPage';
import { AppComparisonPage } from './pages/AppComparisonPage';
import { ReportsPage } from './pages/ReportsPage';
import { SlackAlertsPage } from './pages/SlackAlertsPage';
import { SettingsIntegrationsPage } from './pages/SettingsIntegrationsPage';

const ProtectedRoute: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { token } = useAuth();
  if (!token) return <Navigate to="/login" replace />;
  return <>{children}</>;
};

export const App: React.FC = () => {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={<LoginRegisterPage />} />
          <Route
            path="/"
            element={
              <ProtectedRoute>
                <Layout />
              </ProtectedRoute>
            }
          >
            <Route index element={<CommandCenterPage />} />
            <Route path="pipelines" element={<PipelineMonitorPage />} />
            <Route path="docker" element={<DockerIntelligencePage />} />
            <Route path="analytics" element={<CarbonAnalyticsPage />} />
            <Route path="optimizations" element={<OptimizationCenterPage />} />
            <Route path="deployments" element={<DeploymentManagerPage />} />
            <Route path="comparison" element={<AppComparisonPage />} />
            <Route path="reports" element={<ReportsPage />} />
            <Route path="slack" element={<SlackAlertsPage />} />
            <Route path="settings" element={<SettingsIntegrationsPage />} />
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
};

export default App;
