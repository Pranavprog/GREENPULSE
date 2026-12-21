import React, { useEffect, useState } from 'react';
import { Bar, BarChart, CartesianGrid, Legend, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { ArrowRight, Check, ChevronDown, ChevronRight, Play, RefreshCw, X } from 'lucide-react';
import { apiRequest } from '../api/client';
import { StatusBadge, toneForStatus } from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';

interface Recommendation {
  id: number;
  ruleCode: string;
  title: string;
  identifiedProblem: string;
  affectedResource: string;
  currentConfiguration: string;
  recommendedConfiguration: string;
  expectedResourceImpact: string;
  estimatedEnergySavingsKwhMonthly: number;
  estimatedCarbonSavingsGco2eMonthly: number;
  riskLevel: string;
  explanation: string;
  approvalStatus: string;
  productionResource: boolean;
}

interface ActionRecord {
  id: number;
  affectedResource: string;
  actionType: string;
  executedBy: string;
  beforeCarbonGco2e: number;
  afterCarbonGco2e: number;
  estimatedAvoidedGco2e: number;
  executionOutput: string;
}

export const OptimizationCenterPage: React.FC = () => {
  const { hasRole } = useAuth();
  const [allRecs, setAllRecs] = useState<Recommendation[]>([]);
  const [actions, setActions] = useState<ActionRecord[]>([]);
  const [mainTab, setMainTab] = useState<'recommendations' | 'outcomes'>('recommendations');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');
  const [expandedId, setExpandedId] = useState<number | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [scanning, setScanning] = useState(false);

  const load = async () => {
    const [rList, aList] = await Promise.all([
      apiRequest<Recommendation[]>('/optimizations?status=ALL'),
      apiRequest<ActionRecord[]>('/optimizations/actions'),
    ]);
    setAllRecs(rList);
    setActions(aList);
  };

  useEffect(() => {
    load();
  }, []);

  const filtered = statusFilter === 'ALL' ? allRecs : allRecs.filter((r) => r.approvalStatus === statusFilter);
  const pendingCount = allRecs.filter((r) => r.approvalStatus === 'PENDING_APPROVAL').length;
  const potentialCo2 = allRecs
    .filter((r) => r.approvalStatus !== 'REJECTED')
    .reduce((s, r) => s + r.estimatedCarbonSavingsGco2eMonthly, 0);
  const avoidedCo2 = actions.reduce((s, a) => s + a.estimatedAvoidedGco2e, 0);

  const handleScan = async () => {
    setScanning(true);
    try {
      const res = await apiRequest<{ newRecommendationsCount: number }>('/optimizations/scan', { method: 'POST' });
      setMessage(res.newRecommendationsCount > 0 ? `Found ${res.newRecommendationsCount} new opportunity(s).` : 'All recommendations are up to date.');
      await load();
    } finally {
      setScanning(false);
    }
  };

  const handleApprove = async (r: Recommendation) => {
    await apiRequest(`/optimizations/${r.id}/approve`, { method: 'POST' });
    setMessage(`Approved "${r.title}". Click Apply to execute.`);
    await load();
  };

  const handleReject = async (r: Recommendation) => {
    await apiRequest(`/optimizations/${r.id}/reject`, { method: 'POST', body: JSON.stringify({ reason: 'Deferred by operator' }) });
    setMessage(`Rejected "${r.title}".`);
    await load();
  };

  const handleExecute = async (r: Recommendation) => {
    const confirmProd = r.productionResource
      ? window.confirm(`Confirm production optimization on "${r.affectedResource}"?`)
      : false;
    if (r.productionResource && !confirmProd) return;

    const action = await apiRequest<ActionRecord>(`/optimizations/${r.id}/execute`, {
      method: 'POST',
      body: JSON.stringify({ confirmProductionChange: confirmProd }),
    });
    setMessage(`Applied: ${action.executionOutput} (-${action.estimatedAvoidedGco2e.toFixed(1)} gCO2e/mo est.)`);
    await load();
  };

  const chartData = actions.map((a) => ({
    name: a.affectedResource.length > 16 ? a.affectedResource.slice(0, 16) + '…' : a.affectedResource,
    Before: Number(a.beforeCarbonGco2e.toFixed(1)),
    After: Number(a.afterCarbonGco2e.toFixed(1)),
  }));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold text-white tracking-tight">Optimizations</h1>
          <p className="text-xs text-slate-400 mt-0.5">
            Rule-based waste detection · Review before-and-after changes · Apply safely.
          </p>
        </div>
        {hasRole('ADMINISTRATOR', 'DEVOPS_ENGINEER', 'SUSTAINABILITY_ANALYST') && (
          <button onClick={handleScan} disabled={scanning} className="gp-btn-primary">
            <RefreshCw className={`w-3.5 h-3.5 ${scanning ? 'animate-spin' : ''}`} />
            Scan for Waste
          </button>
        )}
      </div>

      {/* Minimal 3-Metric Summary */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="gp-card p-4">
          <div className="text-xs text-slate-400">Pending Review</div>
          <div className="text-2xl font-semibold font-mono text-white mt-1">{pendingCount}</div>
        </div>
        <div className="gp-card p-4">
          <div className="text-xs text-slate-400">Potential Monthly Savings</div>
          <div className="text-2xl font-semibold font-mono text-white mt-1">
            {potentialCo2.toFixed(0)} <span className="text-xs font-normal text-slate-500">gCO2e</span>
          </div>
        </div>
        <div className="gp-card p-4 border-emerald-500/25">
          <div className="text-xs text-slate-400">Achieved Avoided Carbon</div>
          <div className="text-2xl font-semibold font-mono text-emerald-400 mt-1">
            {avoidedCo2.toFixed(0)} <span className="text-xs font-normal text-slate-500">gCO2e</span>
          </div>
        </div>
      </div>

      {message && (
        <div className="px-4 py-2.5 rounded-lg bg-emerald-500/10 border border-emerald-500/25 text-xs text-emerald-300 flex items-center justify-between">
          <span>{message}</span>
          <button onClick={() => setMessage(null)} className="opacity-60 hover:opacity-100"><X className="w-3.5 h-3.5" /></button>
        </div>
      )}

      {/* Clean Tabs + Status Filter */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="gp-tabs">
          <button onClick={() => setMainTab('recommendations')} className={mainTab === 'recommendations' ? 'gp-tab-active' : 'gp-tab'}>
            Recommendations ({allRecs.length})
          </button>
          <button onClick={() => setMainTab('outcomes')} className={mainTab === 'outcomes' ? 'gp-tab-active' : 'gp-tab'}>
            Applied Savings ({actions.length})
          </button>
        </div>

        {mainTab === 'recommendations' && (
          <div className="flex gap-1.5 text-xs">
            {[
              { k: 'ALL', l: 'All' },
              { k: 'PENDING_APPROVAL', l: 'Pending' },
              { k: 'APPROVED', l: 'Approved' },
              { k: 'REJECTED', l: 'Rejected' },
            ].map((f) => (
              <button
                key={f.k}
                onClick={() => setStatusFilter(f.k)}
                className={`px-2.5 py-1 rounded-md text-xs transition-colors ${
                  statusFilter === f.k ? 'bg-white/[0.1] text-white' : 'text-slate-500 hover:text-slate-200'
                }`}
              >
                {f.l}
              </button>
            ))}
          </div>
        )}
      </div>

      {mainTab === 'recommendations' ? (
        <div className="gp-card divide-y divide-white/[0.05] overflow-hidden">
          {filtered.map((r) => {
            const open = expandedId === r.id;
            return (
              <div key={r.id} className="p-4 hover:bg-white/[0.015] transition-colors">
                <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
                  <div
                    onClick={() => setExpandedId(open ? null : r.id)}
                    className="flex items-start gap-2.5 cursor-pointer flex-1 min-w-0"
                  >
                    {open ? (
                      <ChevronDown className="w-4 h-4 text-slate-500 mt-0.5 shrink-0" />
                    ) : (
                      <ChevronRight className="w-4 h-4 text-slate-500 mt-0.5 shrink-0" />
                    )}
                    <div className="min-w-0 space-y-1">
                      <div className="flex items-center gap-2 flex-wrap">
                        <span className="text-sm font-medium text-white">{r.title}</span>
                        <StatusBadge label={r.approvalStatus.replace(/_/g, ' ')} tone={toneForStatus(r.approvalStatus)} />
                        {r.productionResource && <span className="text-[10px] px-1.5 py-0.5 rounded bg-rose-500/15 text-rose-300 font-mono">PROD</span>}
                      </div>
                      <div className="flex flex-wrap items-center gap-2 text-xs font-mono text-slate-400">
                        <span>{r.currentConfiguration}</span>
                        <ArrowRight className="w-3 h-3 text-emerald-400 shrink-0" />
                        <span className="text-emerald-300">{r.recommendedConfiguration}</span>
                      </div>
                    </div>
                  </div>

                  <div className="flex items-center justify-between lg:justify-end gap-4 shrink-0 pl-6 lg:pl-0">
                    <div className="text-right font-mono">
                      <div className="text-xs font-semibold text-emerald-400">~{r.estimatedCarbonSavingsGco2eMonthly.toFixed(0)} gCO2e/mo</div>
                      <div className="text-[10px] text-slate-500">Risk: {r.riskLevel}</div>
                    </div>

                    {hasRole('ADMINISTRATOR', 'DEVOPS_ENGINEER') && (
                      <div className="flex items-center gap-1.5">
                        {r.approvalStatus === 'PENDING_APPROVAL' && (
                          <>
                            <button onClick={() => handleApprove(r)} className="gp-btn-primary py-1.5 px-2.5">
                              <Check className="w-3.5 h-3.5" /> Approve
                            </button>
                            <button onClick={() => handleReject(r)} className="gp-btn-secondary py-1.5 px-2">
                              <X className="w-3.5 h-3.5" />
                            </button>
                          </>
                        )}
                        {r.approvalStatus === 'APPROVED' && (
                          <button onClick={() => handleExecute(r)} className="gp-btn-primary py-1.5 px-3">
                            <Play className="w-3 h-3" /> Apply
                          </button>
                        )}
                      </div>
                    )}
                  </div>
                </div>

                {open && (
                  <div className="mt-3 ml-6 p-3.5 rounded-lg bg-white/[0.025] border border-white/[0.06] text-xs text-slate-300 space-y-1">
                    <div><span className="text-slate-500">Problem:</span> {r.identifiedProblem}</div>
                    <div><span className="text-slate-500">Impact:</span> {r.expectedResourceImpact}</div>
                    <div><span className="text-slate-500">Rule ({r.ruleCode}):</span> {r.explanation}</div>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
          <div className="gp-card">
            <div className="gp-card-header">
              <span className="text-sm font-medium text-white">Before vs After (gCO2e / 30d)</span>
            </div>
            <div className="p-5 h-64">
              {chartData.length === 0 ? (
                <div className="h-full flex items-center justify-center text-xs text-slate-500">No applied optimizations yet.</div>
              ) : (
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={chartData}>
                    <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.05)" />
                    <XAxis dataKey="name" stroke="#94A3B8" fontSize={10} tickLine={false} axisLine={false} />
                    <YAxis stroke="#64748B" fontSize={11} tickLine={false} axisLine={false} />
                    <Tooltip contentStyle={{ backgroundColor: '#0F1412', border: '1px solid rgba(255,255,255,0.1)', borderRadius: '8px', fontSize: '12px' }} />
                    <Legend wrapperStyle={{ fontSize: '11px' }} />
                    <Bar dataKey="Before" fill="#475569" radius={[4, 4, 0, 0]} maxBarSize={32} />
                    <Bar dataKey="After" fill="#10B981" radius={[4, 4, 0, 0]} maxBarSize={32} />
                  </BarChart>
                </ResponsiveContainer>
              )}
            </div>
          </div>

          <div className="gp-card overflow-hidden">
            <div className="gp-card-header">
              <span className="text-sm font-medium text-white">Execution History</span>
            </div>
            <div className="divide-y divide-white/[0.04]">
              {actions.map((a) => (
                <div key={a.id} className="px-5 py-3.5 flex items-center justify-between gap-3 text-xs">
                  <div className="min-w-0">
                    <div className="font-medium text-white">{a.affectedResource}</div>
                    <div className="text-[11px] text-slate-500 truncate">{a.executionOutput}</div>
                  </div>
                  <div className="text-right font-mono shrink-0">
                    <div className="text-emerald-400 font-semibold">-{a.estimatedAvoidedGco2e.toFixed(1)} g</div>
                    <div className="text-[10px] text-slate-500">{a.beforeCarbonGco2e.toFixed(0)} ➔ {a.afterCarbonGco2e.toFixed(0)}g</div>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
