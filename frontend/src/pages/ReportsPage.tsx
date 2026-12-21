import React, { useEffect, useState } from 'react';
import { Download, FileSpreadsheet, FileText, Send, X } from 'lucide-react';
import { apiRequest, downloadBinary } from '../api/client';
import { useAuth } from '../context/AuthContext';

export const ReportsPage: React.FC = () => {
  const { hasRole } = useAuth();
  const [summary, setSummary] = useState<Record<string, any> | null>(null);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [busy, setBusy] = useState<string | null>(null);

  useEffect(() => {
    apiRequest<Record<string, any>>('/dashboard/summary').then(setSummary);
  }, []);

  const handleDownload = async (type: 'csv' | 'pdf') => {
    setBusy(type);
    setStatusMsg(null);
    try {
      await downloadBinary(`/reports/${type}`, `greenpulse-sustainability-report.${type}`);
      setStatusMsg(`Downloaded greenpulse-sustainability-report.${type}.`);
    } catch (err) {
      setStatusMsg(err instanceof Error ? err.message : 'Download failed');
    } finally {
      setBusy(null);
    }
  };

  const handleWeeklySlack = async () => {
    setBusy('slack');
    setStatusMsg(null);
    try {
      const res = await apiRequest<{ message: string; deliveryStatus: string }>('/reports/weekly-slack', { method: 'POST' });
      setStatusMsg(`Slack [${res.deliveryStatus}]: ${res.message}`);
    } finally {
      setBusy(null);
    }
  };

  const kpis = summary?.kpis;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-xl font-semibold text-white tracking-tight">Reports</h1>
        <p className="text-xs text-slate-400 mt-0.5">Export auditable PDF &amp; CSV sustainability datasets or send a Slack digest.</p>
      </div>

      {statusMsg && (
        <div className="px-4 py-2.5 rounded-lg bg-emerald-500/10 border border-emerald-500/25 text-xs text-emerald-300 flex items-center justify-between">
          <span>{statusMsg}</span>
          <button onClick={() => setStatusMsg(null)} className="opacity-60 hover:opacity-100"><X className="w-3.5 h-3.5" /></button>
        </div>
      )}

      {kpis && (
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
          <div className="gp-card p-4">
            <div className="text-xs text-slate-400">Estimated Energy</div>
            <div className="text-xl font-semibold font-mono text-white mt-1">{kpis.estimatedElectricityKwh} <span className="text-xs text-slate-500">kWh</span></div>
          </div>
          <div className="gp-card p-4">
            <div className="text-xs text-slate-400">Estimated Carbon</div>
            <div className="text-xl font-semibold font-mono text-white mt-1">{kpis.estimatedCarbonGco2e} <span className="text-xs text-slate-500">gCO2e</span></div>
          </div>
          <div className="gp-card p-4 border-emerald-500/25">
            <div className="text-xs text-slate-400">Avoided Carbon</div>
            <div className="text-xl font-semibold font-mono text-emerald-400 mt-1">{kpis.estimatedEmissionsAvoidedGco2e} <span className="text-xs text-slate-500">gCO2e</span></div>
          </div>
          <div className="gp-card p-4">
            <div className="text-xs text-slate-400">Methodology</div>
            <div className="text-xl font-semibold font-mono text-white mt-1">{kpis.methodologyVersion}</div>
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div className="gp-card p-5 flex flex-col justify-between gap-5">
          <div className="space-y-1.5">
            <FileText className="w-5 h-5 text-emerald-400" />
            <h2 className="text-sm font-medium text-white pt-1">Executive PDF Report</h2>
            <p className="text-xs text-slate-400 leading-relaxed">Formatted summary with methodology disclosure, app carbon breakdown, and applied savings.</p>
          </div>
          <button onClick={() => handleDownload('pdf')} disabled={busy !== null} className="gp-btn-primary w-full">
            <Download className="w-3.5 h-3.5" /> {busy === 'pdf' ? 'Generating...' : 'Download PDF'}
          </button>
        </div>

        <div className="gp-card p-5 flex flex-col justify-between gap-5">
          <div className="space-y-1.5">
            <FileSpreadsheet className="w-5 h-5 text-emerald-400" />
            <h2 className="text-sm font-medium text-white pt-1">Raw CSV Dataset</h2>
            <p className="text-xs text-slate-400 leading-relaxed">Complete builds, deployments, KPIs, and optimization outcomes for spreadsheets or BI tools.</p>
          </div>
          <button onClick={() => handleDownload('csv')} disabled={busy !== null} className="gp-btn-secondary w-full py-2">
            <Download className="w-3.5 h-3.5" /> {busy === 'csv' ? 'Exporting...' : 'Download CSV'}
          </button>
        </div>

        <div className="gp-card p-5 flex flex-col justify-between gap-5">
          <div className="space-y-1.5">
            <Send className="w-5 h-5 text-emerald-400" />
            <h2 className="text-sm font-medium text-white pt-1">Weekly Slack Digest</h2>
            <p className="text-xs text-slate-400 leading-relaxed">Post the current environmental summary directly to your configured Slack channel.</p>
          </div>
          <button
            onClick={handleWeeklySlack}
            disabled={busy !== null || !hasRole('ADMINISTRATOR', 'DEVOPS_ENGINEER', 'SUSTAINABILITY_ANALYST')}
            className="gp-btn-secondary w-full py-2"
          >
            <Send className="w-3.5 h-3.5" /> {busy === 'slack' ? 'Sending...' : 'Send to Slack'}
          </button>
        </div>
      </div>
    </div>
  );
};
