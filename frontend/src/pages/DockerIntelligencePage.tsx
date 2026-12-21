import React, { useEffect, useState } from 'react';
import { ChevronDown, ChevronRight, RefreshCw, Shield, Sliders, StopCircle, X } from 'lucide-react';
import { apiRequest } from '../api/client';
import { StatusBadge, toneForStatus } from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';

interface ContainerItem {
  id: number;
  containerId: string;
  containerName: string;
  applicationName: string;
  image: string;
  environmentType: string;
  status: string;
  dataSource: string;
  cpuUsagePercent: number;
  allocatedVcpus: number;
  memoryUsageMb: number;
  memoryLimitMb: number;
  memoryUtilizationPercent: number;
  networkRxMb: number;
  networkTxMb: number;
  blockReadMb: number;
  blockWriteMb: number;
  uptimeSeconds: number;
  production: boolean;
  findings: string[];
  efficiencyStatus: string;
  estimatedHourlyEnergyKwh: number;
  estimatedHourlyCarbonGco2e: number;
  recommendationSummary: string;
}

export const DockerIntelligencePage: React.FC = () => {
  const { hasRole } = useAuth();
  const [containers, setContainers] = useState<ContainerItem[]>([]);
  const [status, setStatus] = useState<{ connected: boolean; engineVersion?: string; mode: string } | null>(null);
  const [expandedId, setExpandedId] = useState<number | null>(null);
  const [feedback, setFeedback] = useState<{ type: 'ok' | 'info' | 'err'; text: string } | null>(null);
  const [syncing, setSyncing] = useState(false);

  const load = async () => {
    const [list, st] = await Promise.all([
      apiRequest<ContainerItem[]>('/docker/containers'),
      apiRequest<{ connected: boolean; engineVersion?: string; mode: string }>('/docker/status'),
    ]);
    setContainers(list);
    setStatus(st);
  };

  useEffect(() => {
    load();
  }, []);

  const handleSync = async () => {
    setSyncing(true);
    setFeedback(null);
    try {
      const res = await apiRequest<{ connected: boolean; message: string }>('/docker/sync', { method: 'POST' });
      setFeedback({ type: res.connected ? 'ok' : 'info', text: res.message });
      await load();
    } finally {
      setSyncing(false);
    }
  };

  const handleRightSize = async (c: ContainerItem) => {
    const recommended = Math.max(512, Math.ceil((c.memoryUsageMb * 1.6) / 256) * 256);
    setFeedback(null);
    try {
      await apiRequest(`/docker/containers/${c.id}/action`, {
        method: 'POST',
        body: JSON.stringify({ action: 'RIGHTSIZE_MEMORY', newMemoryLimitMb: recommended, explicitProductionAuthorization: false }),
      });
      setFeedback({ type: 'ok', text: `Updated ${c.containerName} memory limit to ${recommended} MB.` });
      await load();
    } catch (err) {
      setFeedback({ type: 'err', text: err instanceof Error ? err.message : 'Action failed' });
    }
  };

  const handleStop = async (c: ContainerItem) => {
    setFeedback(null);
    try {
      await apiRequest(`/docker/containers/${c.id}/action`, {
        method: 'POST',
        body: JSON.stringify({ action: 'STOP', explicitProductionAuthorization: false }),
      });
      setFeedback({ type: 'ok', text: `Stopped non-production container ${c.containerName}.` });
      await load();
    } catch (err) {
      setFeedback({ type: 'err', text: err instanceof Error ? err.message : 'Safeguard blocked action' });
    }
  };

  const runningCount = containers.filter((c) => c.status === 'RUNNING').length;
  const issueCount = containers.filter((c) => c.findings.length > 0).length;
  const totalHourlyCo2 = containers.reduce((sum, c) => sum + c.estimatedHourlyCarbonGco2e, 0);

  return (
    <div className="space-y-6">
      {/* Minimal Header */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold text-white tracking-tight">Docker Containers</h1>
          <p className="text-xs text-slate-400 mt-0.5">
            {runningCount} running · {issueCount} optimization flags · {totalHourlyCo2.toFixed(2)} gCO2e/hr estimated
          </p>
        </div>
        <div className="flex items-center gap-2">
          {status && (
            <StatusBadge
              label={status.connected ? `Docker v${status.engineVersion || ''} Live` : 'Local Dev Mode'}
              tone={status.connected ? 'emerald' : 'amber'}
            />
          )}
          <button onClick={handleSync} disabled={syncing} className="gp-btn-primary">
            <RefreshCw className={`w-3.5 h-3.5 ${syncing ? 'animate-spin' : ''}`} />
            Sync Engine
          </button>
        </div>
      </div>

      {feedback && (
        <div
          className={`px-4 py-2.5 rounded-lg border text-xs flex items-center justify-between gap-2 ${
            feedback.type === 'ok'
              ? 'bg-emerald-500/10 border-emerald-500/25 text-emerald-300'
              : feedback.type === 'info'
              ? 'bg-amber-500/10 border-amber-500/25 text-amber-200'
              : 'bg-rose-500/10 border-rose-500/25 text-rose-300'
          }`}
        >
          <span>{feedback.text}</span>
          <button onClick={() => setFeedback(null)} className="opacity-60 hover:opacity-100"><X className="w-3.5 h-3.5" /></button>
        </div>
      )}

      {/* Clean Table-First Container Inventory */}
      <div className="gp-card overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="text-slate-500 border-b border-white/[0.06]">
              <tr>
                <th className="px-4 py-3 font-medium">Container</th>
                <th className="px-4 py-3 font-medium">Status</th>
                <th className="px-4 py-3 font-medium">CPU</th>
                <th className="px-4 py-3 font-medium min-w-[160px]">Memory</th>
                <th className="px-4 py-3 font-medium text-right">Est. CO2e / hr</th>
                <th className="px-4 py-3 font-medium">Health</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-white/[0.05]">
              {containers.map((c) => {
                const isOpen = expandedId === c.id;
                return (
                  <React.Fragment key={c.id}>
                    <tr
                      onClick={() => setExpandedId(isOpen ? null : c.id)}
                      className="cursor-pointer hover:bg-white/[0.025] transition-colors"
                    >
                      <td className="px-4 py-3.5">
                        <div className="flex items-center gap-2">
                          {isOpen ? <ChevronDown className="w-3.5 h-3.5 text-slate-500" /> : <ChevronRight className="w-3.5 h-3.5 text-slate-500" />}
                          <div>
                            <div className="font-medium text-white flex items-center gap-2">
                              {c.containerName}
                              {c.production && <span className="text-[10px] px-1.5 py-0.5 rounded bg-rose-500/15 text-rose-300 font-mono">PROD</span>}
                            </div>
                            <div className="text-[11px] font-mono text-slate-500">{c.image}</div>
                          </div>
                        </div>
                      </td>
                      <td className="px-4 py-3.5">
                        <StatusBadge label={c.status} tone={toneForStatus(c.status)} />
                      </td>
                      <td className="px-4 py-3.5 font-mono text-slate-200">
                        {c.cpuUsagePercent}% <span className="text-slate-500">/ {c.allocatedVcpus}c</span>
                      </td>
                      <td className="px-4 py-3.5">
                        <div className="flex items-center justify-between font-mono text-[11px] mb-1">
                          <span className="text-slate-200">{c.memoryUsageMb} / {c.memoryLimitMb} MB</span>
                          <span className="text-slate-500">{c.memoryUtilizationPercent}%</span>
                        </div>
                        <div className="h-1 bg-white/[0.06] rounded-full overflow-hidden">
                          <div
                            className={`h-full rounded-full ${c.memoryUtilizationPercent < 30 && c.status === 'RUNNING' ? 'bg-amber-400' : 'bg-emerald-500'}`}
                            style={{ width: `${Math.min(100, c.memoryUtilizationPercent)}%` }}
                          />
                        </div>
                      </td>
                      <td className="px-4 py-3.5 text-right font-mono text-emerald-400">
                        {c.estimatedHourlyCarbonGco2e.toFixed(2)} g
                      </td>
                      <td className="px-4 py-3.5">
                        <StatusBadge
                          label={c.findings.length === 0 ? 'Optimal' : c.findings[0].replace(/_/g, ' ')}
                          tone={c.findings.length === 0 ? 'emerald' : c.findings.includes('EXCESSIVE_CPU') ? 'rose' : 'amber'}
                        />
                      </td>
                    </tr>

                    {isOpen && (
                      <tr className="bg-white/[0.02]">
                        <td colSpan={6} className="px-6 py-4">
                          <div className="flex flex-wrap items-center justify-between gap-4">
                            <div className="space-y-1 max-w-2xl">
                              <div className="text-xs text-slate-200">{c.recommendationSummary}</div>
                              <div className="text-[11px] font-mono text-slate-500">
                                ID: {c.containerId} · Net I/O: {(c.networkRxMb + c.networkTxMb).toFixed(1)} MB · Block I/O: {(c.blockReadMb + c.blockWriteMb).toFixed(1)} MB · Source: {c.dataSource}
                              </div>
                            </div>
                            {hasRole('ADMINISTRATOR', 'DEVOPS_ENGINEER') && c.status === 'RUNNING' && (
                              <div className="flex items-center gap-2">
                                {c.findings.includes('OVER_PROVISIONED_MEMORY') && (
                                  <button onClick={() => handleRightSize(c)} className="gp-btn-secondary">
                                    <Sliders className="w-3.5 h-3.5" /> Right-Size RAM
                                  </button>
                                )}
                                <button onClick={() => handleStop(c)} className="gp-btn-danger">
                                  <StopCircle className="w-3.5 h-3.5" />
                                  {c.production ? 'Test Prod Guard' : 'Stop Container'}
                                </button>
                              </div>
                            )}
                          </div>
                        </td>
                      </tr>
                    )}
                  </React.Fragment>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>

      <p className="text-[11px] text-slate-500 flex items-center gap-1.5">
        <Shield className="w-3.5 h-3.5 text-emerald-500/80" />
        Production containers are protected by a server-side safeguard and are never automatically terminated without authorization. Click any row to inspect details or take action.
      </p>
    </div>
  );
};
