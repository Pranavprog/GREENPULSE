import React, { useEffect, useState } from 'react';
import { ExternalLink, Save, Send, X } from 'lucide-react';
import { apiRequest } from '../api/client';
import { StatusBadge, toneForStatus } from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';

interface SlackConfig {
  deliveryMode: 'WEBHOOK' | 'BOT_API';
  channel: string;
  enabled: boolean;
  webhookConfigured: boolean;
  webhookMasked: string;
  botTokenConfigured: boolean;
  botTokenMasked: string;
  connectionStatus: string;
  eventToggles: Record<string, boolean>;
}

interface SlackLog {
  id: number;
  eventType: string;
  channel: string;
  title: string;
  messageBody: string;
  severity: string;
  deliveryStatus: string;
  httpStatusCode?: number;
  errorMessage?: string;
}

const EVENT_LABELS: Record<string, string> = {
  JENKINS_BUILD_SUCCESS: 'Jenkins Build Success',
  JENKINS_BUILD_FAILURE: 'Jenkins Build Failure',
  DOCKER_THRESHOLD_ALERT: 'Docker Resource Threshold',
  HIGH_CARBON_ESTIMATION: 'High Carbon Estimation',
  OPTIMIZATION_GENERATED: 'Optimization Generated',
  OPTIMIZATION_APPROVED: 'Optimization Approved',
  DEPLOYMENT_COMPLETED: 'Deployment Completed',
  DEPLOYMENT_FAILED: 'Deployment Failed',
  ROLLBACK_INITIATED: 'Rollback Initiated',
  WEEKLY_SUSTAINABILITY_REPORT: 'Weekly Sustainability Report',
};

export const SlackAlertsPage: React.FC = () => {
  const { hasRole } = useAuth();
  const [tab, setTab] = useState<'setup' | 'compose' | 'logs'>('setup');
  const [config, setConfig] = useState<SlackConfig | null>(null);
  const [logs, setLogs] = useState<SlackLog[]>([]);
  const [deliveryMode, setDeliveryMode] = useState<'WEBHOOK' | 'BOT_API'>('WEBHOOK');
  const [webhookUrl, setWebhookUrl] = useState('');
  const [botToken, setBotToken] = useState('');
  const [channel, setChannel] = useState('#greenpulse-alerts');
  const [enabled, setEnabled] = useState(true);
  const [eventToggles, setEventToggles] = useState<Record<string, boolean>>({});
  const [feedback, setFeedback] = useState<{ type: 'ok' | 'warn' | 'err'; text: string } | null>(null);
  const [busy, setBusy] = useState(false);

  const [customTitle, setCustomTitle] = useState('GREENPULSE ALERT — Excessive Memory Allocation');
  const [customEvent, setCustomEvent] = useState('DOCKER_THRESHOLD_ALERT');
  const [customSeverity, setCustomSeverity] = useState('WARNING');
  const [customBody, setCustomBody] = useState(
    'Application: Student-Service\nIssue: Excessive memory allocation detected.\nCurrent allocation: 2 GB (25% avg utilization)\nRecommendation: Review memory limit after load testing.'
  );

  const load = async () => {
    const [cfg, list] = await Promise.all([
      apiRequest<SlackConfig>('/slack/config'),
      apiRequest<SlackLog[]>('/slack/notifications'),
    ]);
    setConfig(cfg);
    setLogs(list);
    setDeliveryMode(cfg.deliveryMode || 'WEBHOOK');
    setChannel(cfg.channel || '#greenpulse-alerts');
    setEnabled(cfg.enabled);
    setEventToggles(cfg.eventToggles || {});
  };

  useEffect(() => {
    load();
  }, []);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setFeedback(null);
    try {
      await apiRequest('/slack/config', {
        method: 'PUT',
        body: JSON.stringify({
          deliveryMode,
          webhookUrl: webhookUrl.trim() || undefined,
          botToken: botToken.trim() || undefined,
          channel,
          enabled,
          eventToggles,
        }),
      });
      setWebhookUrl('');
      setBotToken('');
      setFeedback({ type: 'ok', text: 'Slack settings saved.' });
      await load();
    } catch (err) {
      setFeedback({ type: 'err', text: err instanceof Error ? err.message : 'Save failed' });
    } finally {
      setBusy(false);
    }
  };

  const handleTrigger = async (endpoint: string, label: string) => {
    setBusy(true);
    setFeedback(null);
    try {
      const sent = await apiRequest<SlackLog>(endpoint, { method: 'POST' });
      setFeedback({
        type: sent.deliveryStatus === 'SENT' ? 'ok' : sent.deliveryStatus === 'LOCAL_DEV_LOGGED' ? 'warn' : 'err',
        text:
          sent.deliveryStatus === 'SENT'
            ? `${label} delivered to ${sent.channel} (HTTP ${sent.httpStatusCode || 200}).`
            : sent.errorMessage || `Status: ${sent.deliveryStatus}`,
      });
      await load();
    } finally {
      setBusy(false);
    }
  };

  const handleSendCustom = async (e: React.FormEvent) => {
    e.preventDefault();
    setBusy(true);
    try {
      const sent = await apiRequest<SlackLog>('/slack/send-custom', {
        method: 'POST',
        body: JSON.stringify({ eventType: customEvent, title: customTitle, messageBody: customBody, severity: customSeverity, channel }),
      });
      setFeedback({
        type: sent.deliveryStatus === 'SENT' ? 'ok' : sent.deliveryStatus === 'LOCAL_DEV_LOGGED' ? 'warn' : 'err',
        text: sent.deliveryStatus === 'SENT' ? `Sent to ${sent.channel}.` : sent.errorMessage || sent.deliveryStatus,
      });
      await load();
    } finally {
      setBusy(false);
    }
  };

  const barColor = customSeverity === 'HIGH' ? 'border-l-rose-500' : customSeverity === 'WARNING' ? 'border-l-amber-400' : 'border-l-emerald-500';

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold text-white tracking-tight">Slack Alerts</h1>
          <p className="text-xs text-slate-400 mt-0.5">Block Kit notifications via Incoming Webhook or Bot Token.</p>
        </div>
        <div className="flex items-center gap-2">
          {config && (
            <StatusBadge
              label={config.connectionStatus === 'CONNECTED' ? `Live · ${config.channel}` : `${config.connectionStatus} · ${config.channel}`}
              tone={toneForStatus(config.connectionStatus)}
            />
          )}
          <button onClick={() => handleTrigger('/slack/test', 'Test alert')} disabled={busy} className="gp-btn-primary">
            <Send className="w-3.5 h-3.5" /> Test Alert
          </button>
        </div>
      </div>

      {feedback && (
        <div className={`px-4 py-2.5 rounded-lg border text-xs flex items-center justify-between ${
          feedback.type === 'ok' ? 'bg-emerald-500/10 border-emerald-500/25 text-emerald-300' :
          feedback.type === 'warn' ? 'bg-amber-500/10 border-amber-500/25 text-amber-200' :
          'bg-rose-500/10 border-rose-500/25 text-rose-300'
        }`}>
          <span>{feedback.text}</span>
          <button onClick={() => setFeedback(null)} className="opacity-60 hover:opacity-100"><X className="w-3.5 h-3.5" /></button>
        </div>
      )}

      <div className="gp-tabs">
        <button onClick={() => setTab('setup')} className={tab === 'setup' ? 'gp-tab-active' : 'gp-tab'}>Setup &amp; Events</button>
        <button onClick={() => setTab('compose')} className={tab === 'compose' ? 'gp-tab-active' : 'gp-tab'}>Compose &amp; Preview</button>
        <button onClick={() => setTab('logs')} className={tab === 'logs' ? 'gp-tab-active' : 'gp-tab'}>Delivery Log ({logs.length})</button>
      </div>

      {tab === 'setup' && (
        <form onSubmit={handleSave} className="grid grid-cols-1 lg:grid-cols-12 gap-5">
          <div className="lg:col-span-5 gp-card p-5 space-y-4 text-xs">
            <div className="flex items-center justify-between">
              <span className="text-sm font-medium text-white">Connection</span>
              <a href="https://api.slack.com/apps" target="_blank" rel="noreferrer" className="text-emerald-400 hover:underline inline-flex items-center gap-1">
                Create Slack App <ExternalLink className="w-3 h-3" />
              </a>
            </div>

            <div className="gp-tabs w-full grid grid-cols-2">
              <button type="button" onClick={() => setDeliveryMode('WEBHOOK')} className={deliveryMode === 'WEBHOOK' ? 'gp-tab-active' : 'gp-tab'}>Webhook URL</button>
              <button type="button" onClick={() => setDeliveryMode('BOT_API')} className={deliveryMode === 'BOT_API' ? 'gp-tab-active' : 'gp-tab'}>Bot Token</button>
            </div>

            {deliveryMode === 'WEBHOOK' ? (
              <div>
                <label className="block text-slate-400 mb-1">Incoming Webhook URL</label>
                <input
                  type="password"
                  className="gp-input font-mono"
                  placeholder={config?.webhookConfigured ? `Saved (${config.webhookMasked})` : 'https://hooks.slack.com/services/...'}
                  value={webhookUrl}
                  onChange={(e) => setWebhookUrl(e.target.value)}
                />
              </div>
            ) : (
              <div>
                <label className="block text-slate-400 mb-1">Bot Token (xoxb-...)</label>
                <input
                  type="password"
                  className="gp-input font-mono"
                  placeholder={config?.botTokenConfigured ? `Saved (${config.botTokenMasked})` : 'xoxb-...'}
                  value={botToken}
                  onChange={(e) => setBotToken(e.target.value)}
                />
              </div>
            )}

            <div>
              <label className="block text-slate-400 mb-1">Channel</label>
              <input className="gp-input font-mono" value={channel} onChange={(e) => setChannel(e.target.value)} />
            </div>

            <label className="flex items-center gap-2 text-slate-300 cursor-pointer">
              <input type="checkbox" checked={enabled} onChange={(e) => setEnabled(e.target.checked)} className="accent-emerald-500" />
              Enable Slack notifications
            </label>

            {hasRole('ADMINISTRATOR', 'DEVOPS_ENGINEER') && (
              <button type="submit" disabled={busy} className="gp-btn-primary w-full py-2.5">
                <Save className="w-3.5 h-3.5" /> Save Settings
              </button>
            )}

            <div className="pt-3 border-t border-white/[0.06] flex flex-wrap gap-2">
              <button type="button" onClick={() => handleTrigger('/slack/send-sample-alert', 'Sample alert')} disabled={busy} className="gp-btn-secondary flex-1">
                Sample Alert
              </button>
              <button type="button" onClick={() => handleTrigger('/slack/weekly-report', 'Weekly digest')} disabled={busy} className="gp-btn-secondary flex-1">
                Weekly Digest
              </button>
            </div>
          </div>

          <div className="lg:col-span-7 gp-card p-5 space-y-3">
            <span className="text-sm font-medium text-white block">Automated Event Triggers</span>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
              {Object.entries(EVENT_LABELS).map(([k, label]) => (
                <label key={k} className="flex items-center justify-between px-3 py-2.5 rounded-lg bg-white/[0.02] border border-white/[0.06] text-xs cursor-pointer">
                  <span className="text-slate-200">{label}</span>
                  <input
                    type="checkbox"
                    checked={eventToggles[k] !== false}
                    onChange={(e) => setEventToggles({ ...eventToggles, [k]: e.target.checked })}
                    className="accent-emerald-500"
                  />
                </label>
              ))}
            </div>
          </div>
        </form>
      )}

      {tab === 'compose' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
          <form onSubmit={handleSendCustom} className="gp-card p-5 space-y-3.5 text-xs">
            <span className="text-sm font-medium text-white block">Compose Alert</span>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-slate-400 mb-1">Event</label>
                <select className="gp-input" value={customEvent} onChange={(e) => setCustomEvent(e.target.value)}>
                  {Object.entries(EVENT_LABELS).map(([k, l]) => <option key={k} value={k}>{l}</option>)}
                </select>
              </div>
              <div>
                <label className="block text-slate-400 mb-1">Severity</label>
                <select className="gp-input" value={customSeverity} onChange={(e) => setCustomSeverity(e.target.value)}>
                  <option value="INFO">Info</option>
                  <option value="WARNING">Warning</option>
                  <option value="HIGH">High</option>
                </select>
              </div>
            </div>
            <div>
              <label className="block text-slate-400 mb-1">Title</label>
              <input className="gp-input" value={customTitle} onChange={(e) => setCustomTitle(e.target.value)} required />
            </div>
            <div>
              <label className="block text-slate-400 mb-1">Message</label>
              <textarea rows={4} className="gp-input font-mono text-xs" value={customBody} onChange={(e) => setCustomBody(e.target.value)} required />
            </div>
            <button type="submit" disabled={busy} className="gp-btn-primary w-full py-2.5">
              <Send className="w-3.5 h-3.5" /> Send to Slack
            </button>
          </form>

          <div className="gp-card p-5 space-y-3">
            <div className="flex justify-between text-xs">
              <span className="text-sm font-medium text-white">Slack Preview</span>
              <span className="font-mono text-slate-500">{channel}</span>
            </div>
            <div className="rounded-lg bg-[#16191D] border border-white/[0.08] p-4 space-y-3">
              <div className="flex items-center gap-2 text-xs">
                <span className="w-7 h-7 rounded bg-emerald-600 flex items-center justify-center font-semibold text-white">GP</span>
                <strong className="text-white">GREENPULSE</strong>
                <span className="text-[10px] px-1.5 py-0.5 rounded bg-white/10 text-slate-300">APP</span>
              </div>
              <div className={`border-l-2 ${barColor} pl-3 space-y-2`}>
                <div className="text-xs font-semibold text-white">{customTitle}</div>
                <pre className="p-2.5 rounded bg-black/30 text-[11px] text-slate-300 whitespace-pre-wrap font-mono">{customBody}</pre>
                <div className="text-[10px] text-slate-500">GREENPULSE — Build Smarter. Deploy Greener.</div>
              </div>
            </div>
          </div>
        </div>
      )}

      {tab === 'logs' && (
        <div className="gp-card overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="text-slate-500 border-b border-white/[0.06]">
                <tr>
                  <th className="px-5 py-3 font-medium">Alert</th>
                  <th className="px-4 py-3 font-medium">Channel</th>
                  <th className="px-4 py-3 font-medium">Status</th>
                  <th className="px-5 py-3 font-medium">Details</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/[0.04]">
                {logs.slice(0, 25).map((l) => (
                  <tr key={l.id} className="hover:bg-white/[0.02]">
                    <td className="px-5 py-3">
                      <div className="font-medium text-white">{l.title}</div>
                      <div className="text-[10px] font-mono text-slate-500">{l.eventType}</div>
                    </td>
                    <td className="px-4 py-3 font-mono text-slate-400">{l.channel}</td>
                    <td className="px-4 py-3"><StatusBadge label={l.httpStatusCode ? `${l.deliveryStatus} (${l.httpStatusCode})` : l.deliveryStatus} tone={toneForStatus(l.deliveryStatus)} /></td>
                    <td className="px-5 py-3 text-slate-400 max-w-md truncate" title={l.errorMessage || l.messageBody}>
                      {l.errorMessage || l.messageBody}
                    </td>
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
