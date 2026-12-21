import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { RefreshCw, Save, X } from 'lucide-react';
import { apiRequest } from '../api/client';
import { StatusBadge, toneForStatus } from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';

interface Integration {
  id: number;
  integrationKey: string;
  displayName: string;
  endpointUrl: string;
  username?: string;
  enabled: boolean;
  connectionStatus: string;
  mode: string;
  lastError?: string;
}

interface AuditEntry {
  id: number;
  username: string;
  userRole: string;
  action: string;
  details: string;
}

export const SettingsIntegrationsPage: React.FC = () => {
  const { hasRole } = useAuth();
  const [tab, setTab] = useState<'integrations' | 'carbon' | 'audit'>('integrations');
  const [integrations, setIntegrations] = useState<Integration[]>([]);
  const [apiTokens, setApiTokens] = useState<Record<string, string>>({});
  const [auditLogs, setAuditLogs] = useState<AuditEntry[]>([]);
  const [message, setMessage] = useState<string | null>(null);
  const [refreshing, setRefreshing] = useState(false);

  const [methodology, setMethodology] = useState({
    version: 'GP-EST-v1.0',
    name: 'GreenPulse Estimation Model (v1.0)',
    description: '',
    cpuIdleWattsPerVcpu: 1.15,
    cpuMaxWattsPerVcpu: 4.2,
    memoryWattsPerGb: 0.392,
    defaultPue: 1.58,
    includePue: true,
    defaultRegion: 'IN-SOUTH',
  });

  const load = async (refreshLive = false) => {
    setRefreshing(refreshLive);
    try {
      const [ints, meth] = await Promise.all([
        apiRequest<Integration[]>(`/settings/integrations?refresh=${refreshLive}`),
        apiRequest<typeof methodology>('/carbon/methodology'),
      ]);
      setIntegrations(ints);
      setMethodology(meth);
      if (hasRole('ADMINISTRATOR', 'DEVOPS_ENGINEER', 'SUSTAINABILITY_ANALYST')) {
        const audits = await apiRequest<AuditEntry[]>('/settings/audit-logs');
        setAuditLogs(audits);
      }
    } finally {
      setRefreshing(false);
    }
  };

  useEffect(() => {
    load(true);
  }, []);

  const handleSaveIntegration = async (item: Integration) => {
    await apiRequest(`/settings/integrations/${item.integrationKey}`, {
      method: 'PUT',
      body: JSON.stringify({
        endpointUrl: item.endpointUrl,
        username: item.username,
        apiToken: apiTokens[item.integrationKey] || undefined,
        enabled: item.enabled,
      }),
    });
    setApiTokens((prev) => ({ ...prev, [item.integrationKey]: '' }));
    setMessage(`Saved ${item.displayName}.`);
    await load(false);
  };

  const handleTest = async (key: string) => {
    const res = await apiRequest<Record<string, any>>(`/settings/integrations/${key}/test`, { method: 'POST' });
    setMessage(`[${key}] ${res.message || res.error || (res.connected ? 'Connected' : res.mode)}`);
    await load(false);
  };

  const handleSaveMethodology = async (e: React.FormEvent) => {
    e.preventDefault();
    await apiRequest('/carbon/methodology', { method: 'PUT', body: JSON.stringify(methodology) });
    setMessage(`Updated methodology ${methodology.version}.`);
    await load(false);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold text-white tracking-tight">Settings</h1>
          <p className="text-xs text-slate-400 mt-0.5">Manage DevOps integrations, carbon coefficients, and audit logs.</p>
        </div>
        <div className="gp-tabs">
          <button onClick={() => setTab('integrations')} className={tab === 'integrations' ? 'gp-tab-active' : 'gp-tab'}>Integrations</button>
          <button onClick={() => setTab('carbon')} className={tab === 'carbon' ? 'gp-tab-active' : 'gp-tab'}>Carbon Model</button>
          <button onClick={() => setTab('audit')} className={tab === 'audit' ? 'gp-tab-active' : 'gp-tab'}>Audit Log</button>
        </div>
      </div>

      {message && (
        <div className="px-4 py-2.5 rounded-lg bg-emerald-500/10 border border-emerald-500/25 text-xs text-emerald-300 flex items-center justify-between">
          <span>{message}</span>
          <button onClick={() => setMessage(null)} className="opacity-60 hover:opacity-100"><X className="w-3.5 h-3.5" /></button>
        </div>
      )}

      {tab === 'integrations' && (
        <div className="gp-card overflow-hidden">
          <div className="gp-card-header">
            <span className="text-sm font-medium text-white">External DevOps Integrations</span>
            <button onClick={() => load(true)} disabled={refreshing} className="gp-btn-secondary">
              <RefreshCw className={`w-3.5 h-3.5 ${refreshing ? 'animate-spin' : ''}`} />
              {refreshing ? 'Checking...' : 'Refresh All'}
            </button>
          </div>
          <div className="divide-y divide-white/[0.05]">
            {integrations.map((item, idx) => (
              <div key={item.id} className="p-4 flex flex-col lg:flex-row lg:items-center gap-4">
                <div className="min-w-[190px] space-y-1">
                  <div className="text-sm font-medium text-white">{item.displayName}</div>
                  <StatusBadge label={item.connectionStatus} tone={toneForStatus(item.connectionStatus)} />
                </div>

                <div className="flex-1 space-y-2">
                  <input
                    className="gp-input text-xs font-mono"
                    placeholder={item.integrationKey === 'SLACK' ? 'https://hooks.slack.com/services/...' : 'Endpoint URL'}
                    value={item.endpointUrl || ''}
                    onChange={(e) => {
                      const next = [...integrations];
                      next[idx] = { ...item, endpointUrl: e.target.value };
                      setIntegrations(next);
                    }}
                  />
                  {item.integrationKey === 'JENKINS' && (
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                      <input
                        className="gp-input text-xs font-mono"
                        placeholder="Jenkins Username"
                        value={item.username || ''}
                        onChange={(e) => {
                          const next = [...integrations];
                          next[idx] = { ...item, username: e.target.value };
                          setIntegrations(next);
                        }}
                      />
                      <input
                        type="password"
                        className="gp-input text-xs font-mono"
                        placeholder="Jenkins API Token"
                        value={apiTokens[item.integrationKey] || ''}
                        onChange={(e) => setApiTokens((prev) => ({ ...prev, [item.integrationKey]: e.target.value }))}
                      />
                    </div>
                  )}
                  {item.lastError && <div className="text-[11px] text-slate-400">{item.lastError}</div>}
                  {item.integrationKey === 'SLACK' && (
                    <Link to="/slack" className="text-[11px] text-emerald-400 hover:underline inline-block">
                      Open Slack Alerts Center →
                    </Link>
                  )}
                </div>

                {hasRole('ADMINISTRATOR', 'DEVOPS_ENGINEER') && (
                  <div className="flex items-center gap-2 shrink-0">
                    <button onClick={() => handleSaveIntegration(item)} className="gp-btn-secondary">
                      <Save className="w-3.5 h-3.5" /> Save
                    </button>
                    <button onClick={() => handleTest(item.integrationKey)} className="gp-btn-primary">
                      Test
                    </button>
                  </div>
                )}
              </div>
            ))}
          </div>
        </div>
      )}

      {tab === 'carbon' && (
        <form onSubmit={handleSaveMethodology} className="gp-card p-5 space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4 text-xs">
            <div>
              <label className="block text-slate-400 mb-1">Methodology Version</label>
              <input className="gp-input font-mono" value={methodology.version} onChange={(e) => setMethodology({ ...methodology, version: e.target.value })} />
            </div>
            <div>
              <label className="block text-slate-400 mb-1">CPU Idle (W / vCPU)</label>
              <input type="number" step="0.01" className="gp-input font-mono" value={methodology.cpuIdleWattsPerVcpu} onChange={(e) => setMethodology({ ...methodology, cpuIdleWattsPerVcpu: Number(e.target.value) })} />
            </div>
            <div>
              <label className="block text-slate-400 mb-1">CPU Max (W / vCPU)</label>
              <input type="number" step="0.01" className="gp-input font-mono" value={methodology.cpuMaxWattsPerVcpu} onChange={(e) => setMethodology({ ...methodology, cpuMaxWattsPerVcpu: Number(e.target.value) })} />
            </div>
            <div>
              <label className="block text-slate-400 mb-1">Memory (W / GB)</label>
              <input type="number" step="0.001" className="gp-input font-mono" value={methodology.memoryWattsPerGb} onChange={(e) => setMethodology({ ...methodology, memoryWattsPerGb: Number(e.target.value) })} />
            </div>
            <div>
              <label className="block text-slate-400 mb-1">Datacenter PUE</label>
              <input type="number" step="0.01" className="gp-input font-mono" value={methodology.defaultPue} onChange={(e) => setMethodology({ ...methodology, defaultPue: Number(e.target.value) })} />
            </div>
            <div>
              <label className="block text-slate-400 mb-1">Default Region</label>
              <input className="gp-input font-mono" value={methodology.defaultRegion} onChange={(e) => setMethodology({ ...methodology, defaultRegion: e.target.value })} />
            </div>
          </div>
          <div className="flex items-center justify-between pt-2 border-t border-white/[0.06]">
            <label className="flex items-center gap-2 text-xs text-slate-300 cursor-pointer">
              <input type="checkbox" checked={methodology.includePue} onChange={(e) => setMethodology({ ...methodology, includePue: e.target.checked })} className="accent-emerald-500" />
              Apply PUE (single application)
            </label>
            <button type="submit" disabled={!hasRole('ADMINISTRATOR', 'SUSTAINABILITY_ANALYST')} className="gp-btn-primary">
              <Save className="w-3.5 h-3.5" /> Save Coefficients
            </button>
          </div>
        </form>
      )}

      {tab === 'audit' && (
        <div className="gp-card overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="text-slate-500 border-b border-white/[0.06]">
                <tr>
                  <th className="px-5 py-3 font-medium">Action</th>
                  <th className="px-4 py-3 font-medium">Actor</th>
                  <th className="px-5 py-3 font-medium">Details</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/[0.04]">
                {auditLogs.slice(0, 35).map((a) => (
                  <tr key={a.id} className="hover:bg-white/[0.02]">
                    <td className="px-5 py-2.5 font-mono text-emerald-400">{a.action}</td>
                    <td className="px-4 py-2.5 font-mono text-slate-400">{a.username} ({a.userRole})</td>
                    <td className="px-5 py-2.5 text-slate-300">{a.details}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
};
