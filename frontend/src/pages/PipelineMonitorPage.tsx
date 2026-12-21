import React, { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Ban,
  CheckCircle2,
  GitBranch,
  Loader2,
  Play,
  RefreshCw,
  SkipForward,
  Square,
  Terminal,
  X,
  XCircle,
} from 'lucide-react';
import { apiRequest } from '../api/client';
import { StatusBadge, toneForStatus } from '../components/StatusBadge';

interface Stage {
  id: number;
  stageOrder: number;
  stageName: string;
  status: string;
  durationSeconds: number;
  cpuPercent: number;
  memoryMb: number;
  estimatedEnergyKwh: number;
  estimatedCarbonGco2e: number;
}

interface BuildItem {
  id: number;
  applicationId: number;
  applicationName: string;
  jobName: string;
  buildNumber: number;
  branch: string;
  commitHash: string;
  status: string;
  dataSource: string;
  durationSeconds: number;
  avgCpuPercent: number;
  avgMemoryMb: number;
  estimatedEnergyKwh: number;
  estimatedCarbonGco2e: number;
  cachedDependenciesUsed: boolean;
  logExcerpt: string;
  stages: Stage[];
}

interface AppItem {
  id: number;
  name: string;
}

const SHORT_STAGE_LABELS = ['Checkout', 'Deps', 'Compile', 'Tests', 'Quality', 'Docker', 'Trivy', 'Terraform', 'Deploy', 'Verify'];

export const PipelineMonitorPage: React.FC = () => {
  const [builds, setBuilds] = useState<BuildItem[]>([]);
  const [apps, setApps] = useState<AppItem[]>([]);
  const [selected, setSelected] = useState<BuildItem | null>(null);
  const [statusInfo, setStatusInfo] = useState<{
    connected: boolean;
    authRequired?: boolean;
    jenkinsVersion?: string;
    mode: string;
  } | null>(null);
  const [showBuildDrawer, setShowBuildDrawer] = useState(false);
  const [detailTab, setDetailTab] = useState<'console' | 'stages'>('console');
  const [historyView, setHistoryView] = useState<'matrix' | 'list'>('matrix');
  const [startingBuild, setStartingBuild] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

  const consoleEndRef = useRef<HTMLDivElement | null>(null);

  const [simForm, setSimForm] = useState({
    applicationId: 1,
    branch: 'main',
    targetEnv: 'dev',
    cachedDependenciesUsed: true,
    infraChanged: false,
    failAtStageOrder: 0,
  });

  const loadAll = async (preserveId?: number) => {
    const [bList, aList, st] = await Promise.all([
      apiRequest<BuildItem[]>('/pipelines/builds'),
      apiRequest<AppItem[]>('/applications'),
      apiRequest<{ connected: boolean; authRequired?: boolean; jenkinsVersion?: string; mode: string }>('/pipelines/status'),
    ]);
    setBuilds(bList);
    setApps(aList);
    setStatusInfo(st);

    if (preserveId) {
      const found = bList.find((b) => b.id === preserveId);
      if (found) setSelected(found);
    } else if (bList.length > 0 && !selected) {
      setSelected(bList[0]);
    }
    if (aList.length > 0 && !aList.some((a) => a.id === simForm.applicationId)) {
      setSimForm((f) => ({ ...f, applicationId: aList[0].id }));
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  useEffect(() => {
    if (!selected || selected.status !== 'RUNNING') return;
    const interval = window.setInterval(async () => {
      try {
        const latest = await apiRequest<BuildItem>(`/pipelines/builds/${selected.id}`);
        setSelected(latest);
        setBuilds((prev) => prev.map((b) => (b.id === latest.id ? latest : b)));
        if (latest.status !== 'RUNNING') {
          window.clearInterval(interval);
          loadAll(latest.id);
        }
      } catch {
        window.clearInterval(interval);
      }
    }, 1000);
    return () => window.clearInterval(interval);
  }, [selected?.id, selected?.status]);

  useEffect(() => {
    if (detailTab === 'console' && selected?.status === 'RUNNING') {
      consoleEndRef.current?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    }
  }, [selected?.logExcerpt, detailTab]);

  const handleSync = async () => {
    const res = await apiRequest<{ message: string }>('/pipelines/sync', { method: 'POST' });
    setNotice(res.message);
    await loadAll(selected?.id);
  };

  const handleBuildNow = async (e: React.FormEvent) => {
    e.preventDefault();
    setStartingBuild(true);
    setNotice(null);
    try {
      const created = await apiRequest<BuildItem>('/pipelines/simulate', {
        method: 'POST',
        body: JSON.stringify({
          applicationId: simForm.applicationId,
          branch: simForm.branch,
          targetEnv: simForm.targetEnv,
          cachedDependenciesUsed: simForm.cachedDependenciesUsed,
          infraChanged: simForm.infraChanged,
          failAtStageOrder: simForm.failAtStageOrder > 0 ? simForm.failAtStageOrder : null,
        }),
      });
      setSelected(created);
      setBuilds((prev) => [created, ...prev]);
      setShowBuildDrawer(false);
      setDetailTab('console');
    } finally {
      setStartingBuild(false);
    }
  };

  const handleAbort = async (buildId: number) => {
    const aborted = await apiRequest<BuildItem>(`/pipelines/builds/${buildId}/abort`, { method: 'POST' });
    setSelected(aborted);
    setBuilds((prev) => prev.map((b) => (b.id === aborted.id ? aborted : b)));
  };

  const completedStages = selected
    ? selected.stages.filter((s) => ['SUCCESS', 'FAILURE', 'SKIPPED', 'ABORTED'].includes(s.status)).length
    : 0;
  const progressPct = selected ? Math.round((completedStages / Math.max(1, selected.stages.length)) * 100) : 0;

  return (
    <div className="space-y-6">
      {/* Minimal Header */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold text-white tracking-tight">Pipelines</h1>
          <p className="text-xs text-slate-400 mt-0.5">10-stage Jenkins execution, console streaming, and per-stage carbon telemetry.</p>
        </div>
        <div className="flex items-center gap-2">
          {statusInfo && (
            <Link to="/settings" title="Configure Jenkins in Settings">
              <StatusBadge
                label={
                  statusInfo.connected
                    ? `Jenkins ${statusInfo.jenkinsVersion || ''} Live`
                    : statusInfo.authRequired
                    ? `Jenkins ${statusInfo.jenkinsVersion || ''} · Add Token`
                    : 'Simulator Mode'
                }
                tone={statusInfo.connected ? 'emerald' : statusInfo.authRequired ? 'sky' : 'amber'}
              />
            </Link>
          )}
          <button onClick={handleSync} className="gp-btn-secondary">
            <RefreshCw className="w-3.5 h-3.5" /> Sync
          </button>
          <button onClick={() => setShowBuildDrawer((v) => !v)} className="gp-btn-primary">
            <Play className="w-3.5 h-3.5" /> Run Pipeline
          </button>
        </div>
      </div>

      {notice && (
        <div className="px-4 py-2.5 rounded-lg bg-white/[0.04] border border-white/[0.08] text-xs text-slate-300 flex items-center justify-between">
          <span>{notice}</span>
          <button onClick={() => setNotice(null)} className="text-slate-500 hover:text-white"><X className="w-3.5 h-3.5" /></button>
        </div>
      )}

      {/* Collapsible Build Parameters Drawer */}
      {showBuildDrawer && (
        <form onSubmit={handleBuildNow} className="gp-card p-5 space-y-4">
          <div className="flex items-center justify-between">
            <span className="text-sm font-medium text-white">Build with Parameters</span>
            <button type="button" onClick={() => setShowBuildDrawer(false)} className="text-slate-500 hover:text-white">
              <X className="w-4 h-4" />
            </button>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 text-xs">
            <div>
              <label className="block text-slate-400 mb-1">Application</label>
              <select className="gp-input" value={simForm.applicationId} onChange={(e) => setSimForm({ ...simForm, applicationId: Number(e.target.value) })}>
                {apps.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
              </select>
            </div>
            <div>
              <label className="block text-slate-400 mb-1">Branch</label>
              <input className="gp-input font-mono" value={simForm.branch} onChange={(e) => setSimForm({ ...simForm, branch: e.target.value })} required />
            </div>
            <div>
              <label className="block text-slate-400 mb-1">Environment</label>
              <select className="gp-input" value={simForm.targetEnv} onChange={(e) => setSimForm({ ...simForm, targetEnv: e.target.value })}>
                <option value="dev">dev</option>
                <option value="staging">staging</option>
                <option value="prod">prod</option>
              </select>
            </div>
            <div>
              <label className="block text-slate-400 mb-1">Failure Scenario</label>
              <select className="gp-input" value={simForm.failAtStageOrder} onChange={(e) => setSimForm({ ...simForm, failAtStageOrder: Number(e.target.value) })}>
                <option value={0}>None (Success)</option>
                <option value={4}>Fail Unit Testing</option>
                <option value={7}>Fail Trivy CVE Scan</option>
              </select>
            </div>
          </div>
          <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
            <div className="flex flex-wrap gap-5 text-xs text-slate-300">
              <label className="flex items-center gap-2 cursor-pointer">
                <input type="checkbox" checked={simForm.cachedDependenciesUsed} onChange={(e) => setSimForm({ ...simForm, cachedDependenciesUsed: e.target.checked })} className="accent-emerald-500" />
                Warm Dependency Cache
              </label>
              <label className="flex items-center gap-2 cursor-pointer">
                <input type="checkbox" checked={simForm.infraChanged} onChange={(e) => setSimForm({ ...simForm, infraChanged: e.target.checked })} className="accent-emerald-500" />
                Run Terraform Stage
              </label>
            </div>
            <button type="submit" disabled={startingBuild} className="gp-btn-primary">
              {startingBuild ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <Play className="w-3.5 h-3.5" />}
              Start Build
            </button>
          </div>
        </form>
      )}

      {/* Selected Build — Clean Blue Ocean Flow + Console/Stages Tabs */}
      {selected && (
        <div className="gp-card overflow-hidden">
          <div className="gp-card-header flex-wrap">
            <div className="flex items-center gap-3 flex-wrap">
              <span className="text-sm font-semibold text-white font-mono">
                {selected.jobName} #{selected.buildNumber}
              </span>
              <StatusBadge label={selected.status} tone={toneForStatus(selected.status)} />
              <span className="text-xs text-slate-400 font-mono flex items-center gap-1">
                <GitBranch className="w-3 h-3 text-slate-500" /> {selected.branch}
              </span>
              <span className="text-xs text-slate-400 font-mono">{selected.durationSeconds}s</span>
              <span className="text-xs text-emerald-400 font-mono">{selected.estimatedCarbonGco2e.toFixed(2)} gCO2e</span>
            </div>
            <div className="flex items-center gap-2">
              {selected.status === 'RUNNING' && (
                <button onClick={() => handleAbort(selected.id)} className="gp-btn-danger">
                  <Square className="w-3 h-3" /> Abort
                </button>
              )}
              <div className="gp-tabs">
                <button onClick={() => setDetailTab('console')} className={detailTab === 'console' ? 'gp-tab-active' : 'gp-tab'}>
                  Console
                </button>
                <button onClick={() => setDetailTab('stages')} className={detailTab === 'stages' ? 'gp-tab-active' : 'gp-tab'}>
                  Metrics
                </button>
              </div>
            </div>
          </div>

          <div className="h-1 bg-white/[0.04] w-full">
            <div
              className={`h-full transition-all duration-500 ${
                selected.status === 'FAILURE' ? 'bg-rose-500' : selected.status === 'ABORTED' ? 'bg-amber-500' : 'bg-emerald-500'
              }`}
              style={{ width: `${selected.status === 'RUNNING' ? Math.max(8, progressPct) : 100}%` }}
            />
          </div>

          {/* Minimal Horizontal Pipeline Nodes */}
          <div className="px-5 py-5 overflow-x-auto">
            <div className="flex items-start min-w-[820px] justify-between">
              {selected.stages.map((s, idx) => (
                <React.Fragment key={s.id}>
                  <div className="flex flex-col items-center w-20 shrink-0 text-center">
                    <StageNode status={s.status} order={s.stageOrder} />
                    <div className="text-[11px] text-slate-300 mt-1.5 font-medium truncate w-full" title={s.stageName}>
                      {SHORT_STAGE_LABELS[idx] || s.stageName}
                    </div>
                    <div className="text-[10px] font-mono text-slate-500">
                      {s.status === 'RUNNING' ? 'running' : s.status === 'SKIPPED' ? 'skip' : s.status === 'QUEUED' ? '—' : `${s.durationSeconds}s`}
                    </div>
                  </div>
                  {idx < selected.stages.length - 1 && (
                    <div className="flex-1 flex items-center pt-3.5 px-0.5">
                      <div className={`h-px w-full ${s.status === 'SUCCESS' ? 'bg-emerald-500/60' : s.status === 'FAILURE' ? 'bg-rose-500/60' : 'bg-white/[0.08]'}`} />
                    </div>
                  )}
                </React.Fragment>
              ))}
            </div>
          </div>

          {detailTab === 'console' ? (
            <div className="border-t border-white/[0.06] bg-[#070A09] px-5 py-3.5 max-h-60 overflow-y-auto font-mono text-[11px] leading-relaxed">
              {(selected.logExcerpt || 'Waiting for executor...').split('\n').map((line, i) => {
                let cls = 'text-slate-400';
                if (line.includes('ERROR:') || line.includes('FAILURE')) cls = 'text-rose-400';
                else if (line.includes('SUCCESS') || line.includes('PASSED') || line.includes('HTTP 200')) cls = 'text-emerald-400';
                else if (line.includes('[Pipeline]')) cls = 'text-sky-400';
                else if (line.includes('Carbon Summary')) cls = 'text-amber-300';
                return <div key={i} className={cls}>{line || '\u00A0'}</div>;
              })}
              <div ref={consoleEndRef} />
            </div>
          ) : (
            <div className="border-t border-white/[0.06] overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="text-slate-500 border-b border-white/[0.06]">
                  <tr>
                    <th className="px-5 py-2.5 font-medium">Stage</th>
                    <th className="px-4 py-2.5 font-medium">Status</th>
                    <th className="px-4 py-2.5 font-medium">Duration</th>
                    <th className="px-4 py-2.5 font-medium">CPU / Mem</th>
                    <th className="px-5 py-2.5 font-medium text-right">Est. Carbon</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-white/[0.04] font-mono">
                  {selected.stages.map((s) => (
                    <tr key={s.id}>
                      <td className="px-5 py-2 font-sans text-slate-200">{s.stageOrder}. {s.stageName}</td>
                      <td className="px-4 py-2"><StatusBadge label={s.status} tone={toneForStatus(s.status)} /></td>
                      <td className="px-4 py-2 text-slate-400">{s.durationSeconds}s</td>
                      <td className="px-4 py-2 text-slate-400">{s.cpuPercent}% · {s.memoryMb} MB</td>
                      <td className="px-5 py-2 text-right text-emerald-400">{s.estimatedCarbonGco2e.toFixed(3)} g</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* Build History */}
      <div className="gp-card overflow-hidden">
        <div className="gp-card-header">
          <span className="text-sm font-medium text-white">Recent Builds ({builds.length})</span>
          <div className="gp-tabs">
            <button onClick={() => setHistoryView('matrix')} className={historyView === 'matrix' ? 'gp-tab-active' : 'gp-tab'}>Stage View</button>
            <button onClick={() => setHistoryView('list')} className={historyView === 'list' ? 'gp-tab-active' : 'gp-tab'}>List</button>
          </div>
        </div>

        {historyView === 'matrix' ? (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="text-slate-500 border-b border-white/[0.06]">
                <tr>
                  <th className="px-4 py-2.5 font-medium min-w-[160px]">Build</th>
                  {SHORT_STAGE_LABELS.map((l) => <th key={l} className="px-1.5 py-2.5 text-center font-medium text-[11px]">{l}</th>)}
                  <th className="px-4 py-2.5 text-right font-medium">CO2e</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/[0.04]">
                {builds.map((b) => (
                  <tr
                    key={b.id}
                    onClick={() => setSelected(b)}
                    className={`cursor-pointer transition-colors ${selected?.id === b.id ? 'bg-emerald-500/[0.07]' : 'hover:bg-white/[0.025]'}`}
                  >
                    <td className="px-4 py-2.5">
                      <div className="font-mono text-white font-medium">#{b.buildNumber} {b.applicationName}</div>
                      <div className="text-[10px] font-mono text-slate-500">{b.branch} · {b.durationSeconds}s</div>
                    </td>
                    {b.stages.map((s) => (
                      <td key={s.id} className="px-1 py-2 text-center">
                        <span className={`inline-block w-12 py-1 rounded text-[10px] font-mono ${stagePill(s.status)}`}>
                          {s.status === 'RUNNING' ? '...' : s.status === 'SKIPPED' ? 'skip' : s.status === 'QUEUED' ? '—' : `${s.durationSeconds}s`}
                        </span>
                      </td>
                    ))}
                    <td className="px-4 py-2.5 text-right font-mono text-emerald-400">{b.estimatedCarbonGco2e.toFixed(2)}g</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="text-slate-500 border-b border-white/[0.06]">
                <tr>
                  <th className="px-5 py-2.5 font-medium">Build</th>
                  <th className="px-4 py-2.5 font-medium">Branch</th>
                  <th className="px-4 py-2.5 font-medium">Status</th>
                  <th className="px-4 py-2.5 font-medium">Duration</th>
                  <th className="px-4 py-2.5 font-medium">Est. Energy</th>
                  <th className="px-5 py-2.5 font-medium text-right">Est. Carbon</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/[0.04]">
                {builds.map((b) => (
                  <tr key={b.id} onClick={() => setSelected(b)} className={`cursor-pointer ${selected?.id === b.id ? 'bg-emerald-500/[0.07]' : 'hover:bg-white/[0.025]'}`}>
                    <td className="px-5 py-3 font-mono text-white">{b.jobName} #{b.buildNumber}</td>
                    <td className="px-4 py-3 font-mono text-slate-400">{b.branch}</td>
                    <td className="px-4 py-3"><StatusBadge label={b.status} tone={toneForStatus(b.status)} /></td>
                    <td className="px-4 py-3 font-mono text-slate-400">{b.durationSeconds}s</td>
                    <td className="px-4 py-3 font-mono text-slate-300">{b.estimatedEnergyKwh.toFixed(5)} kWh</td>
                    <td className="px-5 py-3 text-right font-mono text-emerald-400">{b.estimatedCarbonGco2e.toFixed(2)} g</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
};

const StageNode: React.FC<{ status: string; order: number }> = ({ status, order }) => {
  const s = (status || '').toUpperCase();
  if (s === 'RUNNING') return <div className="w-7 h-7 rounded-full bg-sky-500/15 border border-sky-400 flex items-center justify-center text-sky-300"><Loader2 className="w-3.5 h-3.5 animate-spin" /></div>;
  if (s === 'SUCCESS') return <div className="w-7 h-7 rounded-full bg-emerald-500/15 border border-emerald-500/70 flex items-center justify-center text-emerald-400"><CheckCircle2 className="w-3.5 h-3.5" /></div>;
  if (s === 'FAILURE') return <div className="w-7 h-7 rounded-full bg-rose-500/15 border border-rose-500/70 flex items-center justify-center text-rose-400"><XCircle className="w-3.5 h-3.5" /></div>;
  if (s === 'SKIPPED') return <div className="w-7 h-7 rounded-full border border-dashed border-white/20 flex items-center justify-center text-slate-500"><SkipForward className="w-3 h-3" /></div>;
  if (s === 'ABORTED') return <div className="w-7 h-7 rounded-full bg-amber-500/15 border border-amber-500/70 flex items-center justify-center text-amber-400"><Ban className="w-3.5 h-3.5" /></div>;
  return <div className="w-7 h-7 rounded-full border border-white/10 flex items-center justify-center text-slate-500 text-[11px] font-mono">{order}</div>;
};

function stagePill(status: string): string {
  switch ((status || '').toUpperCase()) {
    case 'SUCCESS': return 'bg-emerald-500/10 text-emerald-300';
    case 'RUNNING': return 'bg-sky-500/15 text-sky-300 animate-pulse';
    case 'FAILURE': return 'bg-rose-500/15 text-rose-300';
    case 'ABORTED': return 'bg-amber-500/15 text-amber-300';
    default: return 'bg-white/[0.03] text-slate-500';
  }
}
