import React, { useEffect, useState } from 'react';
import { Check, Plus, Rocket, RotateCcw, ShieldAlert, X } from 'lucide-react';
import { apiRequest } from '../api/client';
import { StatusBadge, toneForStatus } from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';

interface EnvItem {
  id: number;
  applicationId: number;
  applicationName: string;
  name: string;
  environmentType: string;
  regionCode: string;
  terraformWorkspace: string;
  allocatedVcpus: number;
  allocatedMemoryGb: number;
  containerReplicas: number;
}

interface DeploymentItem {
  id: number;
  applicationName: string;
  environmentName: string;
  environmentType: string;
  regionCode: string;
  versionTag: string;
  dockerImage: string;
  urgentOrSecurityPatch: boolean;
  status: string;
  healthCheckStatus: string;
  terraformApplied: boolean;
  estimatedCarbonGco2e: number;
}

interface WindowAdvisory {
  regionCode: string;
  currentIntensityGco2PerKwh: number;
  recommendation: string;
  canDefer: boolean;
  message: string;
}

export const DeploymentManagerPage: React.FC = () => {
  const { hasRole } = useAuth();
  const [tab, setTab] = useState<'deployments' | 'environments'>('deployments');
  const [showNew, setShowNew] = useState(false);
  const [envs, setEnvs] = useState<EnvItem[]>([]);
  const [deployments, setDeployments] = useState<DeploymentItem[]>([]);
  const [tfStatus, setTfStatus] = useState<{ connected: boolean; version?: string; mode: string } | null>(null);
  const [advisory, setAdvisory] = useState<WindowAdvisory | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [form, setForm] = useState({
    applicationId: 1,
    environmentId: 1,
    versionTag: 'v1.1.2',
    dockerImage: 'greenpulse/student-service:1.1.2-alpine',
    deploymentType: 'RELEASE',
    urgentOrSecurityPatch: false,
    runTerraformApply: false,
    deferToLowCarbonWindow: false,
    notes: '',
  });

  const load = async () => {
    const [eList, dList, tf] = await Promise.all([
      apiRequest<EnvItem[]>('/deployments/environments'),
      apiRequest<DeploymentItem[]>('/deployments'),
      apiRequest<{ connected: boolean; version?: string; mode: string }>('/deployments/terraform-status'),
    ]);
    setEnvs(eList);
    setDeployments(dList);
    setTfStatus(tf);
    if (eList.length > 0) {
      const target = eList.find((e) => e.id === form.environmentId) || eList[0];
      setForm((f) => ({ ...f, environmentId: target.id, applicationId: target.applicationId }));
      const adv = await apiRequest<WindowAdvisory>(
        `/deployments/carbon-window?regionCode=${target.regionCode}&urgentOrSecurityPatch=${form.urgentOrSecurityPatch}`
      );
      setAdvisory(adv);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const refreshAdvisory = async (envId: number, urgent: boolean) => {
    const env = envs.find((e) => e.id === envId);
    if (!env) return;
    const adv = await apiRequest<WindowAdvisory>(
      `/deployments/carbon-window?regionCode=${env.regionCode}&urgentOrSecurityPatch=${urgent}`
    );
    setAdvisory(adv);
  };

  const handleDeploy = async (e: React.FormEvent) => {
    e.preventDefault();
    const created = await apiRequest<DeploymentItem>('/deployments', { method: 'POST', body: JSON.stringify(form) });
    setFeedback(`Deployment #${created.id} (${created.applicationName} ${created.versionTag}) → ${created.status}.`);
    setShowNew(false);
    await load();
  };

  const handleApprove = async (id: number) => {
    await apiRequest(`/deployments/${id}/approve`, { method: 'POST' });
    setFeedback(`Deployment #${id} approved and deployed.`);
    await load();
  };

  const handleRollback = async (id: number) => {
    await apiRequest(`/deployments/${id}/rollback`, { method: 'POST', body: JSON.stringify({ reason: 'Operator rollback' }) });
    setFeedback(`Rollback executed for deployment #${id}.`);
    await load();
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold text-white tracking-tight">Deployments</h1>
          <p className="text-xs text-slate-400 mt-0.5">Carbon-aware rollouts, Terraform IaC tracking, approvals, and rollbacks.</p>
        </div>
        <div className="flex items-center gap-2">
          {tfStatus && (
            <StatusBadge
              label={tfStatus.connected ? tfStatus.version || 'Terraform Live' : 'Terraform Local'}
              tone={tfStatus.connected ? 'emerald' : 'amber'}
            />
          )}
          <button onClick={() => setShowNew((v) => !v)} className="gp-btn-primary">
            <Plus className="w-3.5 h-3.5" /> New Deployment
          </button>
        </div>
      </div>

      {feedback && (
        <div className="px-4 py-2.5 rounded-lg bg-emerald-500/10 border border-emerald-500/25 text-xs text-emerald-300 flex items-center justify-between">
          <span>{feedback}</span>
          <button onClick={() => setFeedback(null)} className="opacity-60 hover:opacity-100"><X className="w-3.5 h-3.5" /></button>
        </div>
      )}

      {/* Collapsible New Deployment Drawer */}
      {showNew && (
        <form onSubmit={handleDeploy} className="gp-card p-5 space-y-4">
          <div className="flex items-center justify-between">
            <span className="text-sm font-medium text-white">Initiate Deployment</span>
            <button type="button" onClick={() => setShowNew(false)} className="text-slate-500 hover:text-white"><X className="w-4 h-4" /></button>
          </div>

          {advisory && (
            <div className={`px-3.5 py-2.5 rounded-lg border text-xs ${
              advisory.recommendation === 'DEPLOY_IMMEDIATELY'
                ? 'bg-sky-500/10 border-sky-500/25 text-sky-200'
                : advisory.canDefer
                ? 'bg-amber-500/10 border-amber-500/25 text-amber-200'
                : 'bg-emerald-500/10 border-emerald-500/25 text-emerald-200'
            }`}>
              {advisory.message}
            </div>
          )}

          <div className="grid grid-cols-1 md:grid-cols-3 gap-3 text-xs">
            <div>
              <label className="block text-slate-400 mb-1">Environment</label>
              <select
                className="gp-input"
                value={form.environmentId}
                onChange={(e) => {
                  const id = Number(e.target.value);
                  const env = envs.find((x) => x.id === id);
                  setForm({ ...form, environmentId: id, applicationId: env ? env.applicationId : form.applicationId });
                  refreshAdvisory(id, form.urgentOrSecurityPatch);
                }}
              >
                {envs.map((env) => (
                  <option key={env.id} value={env.id}>{env.name} ({env.environmentType} · {env.regionCode})</option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-slate-400 mb-1">Version Tag</label>
              <input className="gp-input font-mono" value={form.versionTag} onChange={(e) => setForm({ ...form, versionTag: e.target.value })} required />
            </div>
            <div>
              <label className="block text-slate-400 mb-1">Docker Image</label>
              <input className="gp-input font-mono" value={form.dockerImage} onChange={(e) => setForm({ ...form, dockerImage: e.target.value })} required />
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
            <div className="flex flex-wrap gap-5 text-xs text-slate-300">
              <label className="flex items-center gap-2 cursor-pointer">
                <input
                  type="checkbox"
                  checked={form.urgentOrSecurityPatch}
                  onChange={(e) => {
                    const checked = e.target.checked;
                    setForm({ ...form, urgentOrSecurityPatch: checked, deferToLowCarbonWindow: checked ? false : form.deferToLowCarbonWindow });
                    refreshAdvisory(form.environmentId, checked);
                  }}
                  className="accent-rose-500"
                />
                <ShieldAlert className="w-3.5 h-3.5 text-rose-400" /> Urgent / Security Patch
              </label>
              <label className="flex items-center gap-2 cursor-pointer">
                <input type="checkbox" checked={form.runTerraformApply} onChange={(e) => setForm({ ...form, runTerraformApply: e.target.checked })} className="accent-emerald-500" />
                Apply Terraform
              </label>
              <label className={`flex items-center gap-2 cursor-pointer ${form.urgentOrSecurityPatch ? 'opacity-40' : ''}`}>
                <input
                  type="checkbox"
                  disabled={form.urgentOrSecurityPatch}
                  checked={form.deferToLowCarbonWindow}
                  onChange={(e) => setForm({ ...form, deferToLowCarbonWindow: e.target.checked })}
                  className="accent-emerald-500"
                />
                Defer to Low-Carbon Window
              </label>
            </div>
            <button type="submit" className="gp-btn-primary">
              <Rocket className="w-3.5 h-3.5" /> Deploy
            </button>
          </div>
        </form>
      )}

      <div className="gp-tabs">
        <button onClick={() => setTab('deployments')} className={tab === 'deployments' ? 'gp-tab-active' : 'gp-tab'}>
          History ({deployments.length})
        </button>
        <button onClick={() => setTab('environments')} className={tab === 'environments' ? 'gp-tab-active' : 'gp-tab'}>
          Environments ({envs.length})
        </button>
      </div>

      {tab === 'deployments' ? (
        <div className="gp-card overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="text-slate-500 border-b border-white/[0.06]">
                <tr>
                  <th className="px-5 py-3 font-medium">Release</th>
                  <th className="px-4 py-3 font-medium">Environment</th>
                  <th className="px-4 py-3 font-medium">Status</th>
                  <th className="px-4 py-3 font-medium">Terraform</th>
                  <th className="px-4 py-3 font-medium text-right">Est. CO2e</th>
                  <th className="px-5 py-3 font-medium text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/[0.04]">
                {deployments.map((d) => (
                  <tr key={d.id} className="hover:bg-white/[0.02]">
                    <td className="px-5 py-3.5">
                      <div className="font-medium text-white flex items-center gap-2">
                        {d.applicationName} <span className="font-mono text-emerald-400">{d.versionTag}</span>
                        {d.urgentOrSecurityPatch && <span className="text-[10px] px-1.5 py-0.5 rounded bg-rose-500/15 text-rose-300">URGENT</span>}
                      </div>
                      <div className="text-[11px] font-mono text-slate-500">{d.dockerImage}</div>
                    </td>
                    <td className="px-4 py-3.5">
                      <div className="text-slate-200">{d.environmentName}</div>
                      <div className="text-[11px] text-slate-500">{d.environmentType} · {d.regionCode}</div>
                    </td>
                    <td className="px-4 py-3.5"><StatusBadge label={d.status} tone={toneForStatus(d.status)} /></td>
                    <td className="px-4 py-3.5 text-slate-400">{d.terraformApplied ? 'Applied' : 'App-only'}</td>
                    <td className="px-4 py-3.5 text-right font-mono text-emerald-400">{d.estimatedCarbonGco2e.toFixed(3)} g</td>
                    <td className="px-5 py-3.5 text-right whitespace-nowrap">
                      {hasRole('ADMINISTRATOR', 'DEVOPS_ENGINEER') && d.status === 'AWAITING_APPROVAL' && (
                        <button onClick={() => handleApprove(d.id)} className="gp-btn-primary py-1 px-2.5">
                          <Check className="w-3 h-3" /> Approve
                        </button>
                      )}
                      {hasRole('ADMINISTRATOR', 'DEVOPS_ENGINEER') && d.status === 'DEPLOYED' && (
                        <button onClick={() => handleRollback(d.id)} className="gp-btn-secondary py-1 px-2.5">
                          <RotateCcw className="w-3 h-3" /> Rollback
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {envs.map((env) => (
            <div key={env.id} className="gp-card p-4 space-y-2.5">
              <div className="flex items-center justify-between">
                <StatusBadge label={env.environmentType} tone={env.environmentType === 'PRODUCTION' ? 'rose' : 'emerald'} />
                <span className="text-[11px] font-mono text-slate-500">{env.regionCode}</span>
              </div>
              <div>
                <div className="text-sm font-medium text-white">{env.name}</div>
                <div className="text-xs text-slate-400">{env.applicationName}</div>
              </div>
              <div className="pt-2 border-t border-white/[0.06] flex justify-between text-[11px] font-mono text-slate-400">
                <span>{env.containerReplicas}x · {env.allocatedVcpus}c · {env.allocatedMemoryGb}GB</span>
                <span className="text-emerald-400/80">ws: {env.terraformWorkspace}</span>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
