import React, { useEffect, useState } from 'react';
import { Bar, BarChart, CartesianGrid, Legend, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { AlertTriangle, CheckCircle2, GitCompare } from 'lucide-react';
import { apiRequest } from '../api/client';
import { StatusBadge, toneForStatus } from '../components/StatusBadge';

interface ReleaseItem {
  id: number;
  applicationName: string;
  versionTag: string;
  commitHash: string;
  avgCpuPercent: number;
  avgMemoryMb: number;
  avgResponseTimeMs: number;
  p95ResponseTimeMs: number;
  errorRatePercent: number;
  availabilityPercent: number;
  buildDurationSeconds: number;
  estimatedEnergyKwhPer1kReq: number;
  estimatedCarbonGco2ePer1kReq: number;
}

interface ComparisonResult {
  baseline: ReleaseItem;
  candidate: ReleaseItem;
  deltas: Record<string, number>;
  performanceGuardrailTriggered: boolean;
  verdict: string;
  recommendedVersion: string;
  explanation: string;
}

export const AppComparisonPage: React.FC = () => {
  const [releases, setReleases] = useState<ReleaseItem[]>([]);
  const [baselineId, setBaselineId] = useState<number>(0);
  const [candidateId, setCandidateId] = useState<number>(0);
  const [result, setResult] = useState<ComparisonResult | null>(null);

  useEffect(() => {
    apiRequest<ReleaseItem[]>('/comparison/releases').then((list) => {
      setReleases(list);
      const student = list.filter((r) => r.applicationName === 'Student-Service');
      const v10 = student.find((r) => r.versionTag === 'v1.0.0') || list[1];
      const v11 = student.find((r) => r.versionTag === 'v1.1.0') || list[0];
      if (v10 && v11) {
        setBaselineId(v10.id);
        setCandidateId(v11.id);
        runCompare(v10.id, v11.id);
      }
    });
  }, []);

  const runCompare = async (bId: number, cId: number) => {
    if (!bId || !cId) return;
    const res = await apiRequest<ComparisonResult>(`/comparison/compare?baselineId=${bId}&candidateId=${cId}`);
    setResult(res);
  };

  const chartData = result
    ? [
        { metric: 'CPU %', Baseline: result.baseline.avgCpuPercent, Candidate: result.candidate.avgCpuPercent },
        { metric: 'RAM (x10MB)', Baseline: +(result.baseline.avgMemoryMb / 10).toFixed(1), Candidate: +(result.candidate.avgMemoryMb / 10).toFixed(1) },
        { metric: 'Latency ms', Baseline: result.baseline.avgResponseTimeMs, Candidate: result.candidate.avgResponseTimeMs },
        { metric: 'Build s', Baseline: result.baseline.buildDurationSeconds, Candidate: result.candidate.buildDurationSeconds },
      ]
    : [];

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-xl font-semibold text-white tracking-tight">Release Compare</h1>
        <p className="text-xs text-slate-400 mt-0.5">Compare version efficiency with automatic performance &amp; reliability regression guardrails.</p>
      </div>

      {/* Compact Picker */}
      <div className="gp-card p-4 flex flex-wrap items-end gap-3">
        <div className="flex-1 min-w-[200px]">
          <label className="block text-[11px] text-slate-400 mb-1">Baseline</label>
          <select className="gp-input" value={baselineId} onChange={(e) => setBaselineId(Number(e.target.value))}>
            {releases.map((r) => (
              <option key={r.id} value={r.id}>{r.applicationName} · {r.versionTag}</option>
            ))}
          </select>
        </div>
        <div className="flex-1 min-w-[200px]">
          <label className="block text-[11px] text-slate-400 mb-1">Candidate</label>
          <select className="gp-input" value={candidateId} onChange={(e) => setCandidateId(Number(e.target.value))}>
            {releases.map((r) => (
              <option key={r.id} value={r.id}>{r.applicationName} · {r.versionTag}</option>
            ))}
          </select>
        </div>
        <button onClick={() => runCompare(baselineId, candidateId)} className="gp-btn-primary py-2.5">
          <GitCompare className="w-3.5 h-3.5" /> Compare
        </button>
      </div>

      {result && (
        <>
          <div
            className={`gp-card p-4 border-l-2 flex items-start gap-3 ${
              result.performanceGuardrailTriggered ? 'border-l-rose-500' : 'border-l-emerald-500'
            }`}
          >
            {result.performanceGuardrailTriggered ? (
              <AlertTriangle className="w-4 h-4 text-rose-400 shrink-0 mt-0.5" />
            ) : (
              <CheckCircle2 className="w-4 h-4 text-emerald-400 shrink-0 mt-0.5" />
            )}
            <div className="space-y-1">
              <div className="flex items-center gap-2 flex-wrap">
                <span className="text-sm font-medium text-white">Recommended: {result.recommendedVersion}</span>
                <StatusBadge label={result.verdict.replace(/_/g, ' ')} tone={toneForStatus(result.verdict)} />
              </div>
              <p className="text-xs text-slate-400 leading-relaxed">{result.explanation}</p>
            </div>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
            <div className="gp-card">
              <div className="gp-card-header">
                <span className="text-sm font-medium text-white">Resource &amp; Latency Profile</span>
              </div>
              <div className="p-5 h-72">
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={chartData}>
                    <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.05)" />
                    <XAxis dataKey="metric" stroke="#94A3B8" fontSize={11} tickLine={false} axisLine={false} />
                    <YAxis stroke="#64748B" fontSize={11} tickLine={false} axisLine={false} />
                    <Tooltip contentStyle={{ backgroundColor: '#0F1412', border: '1px solid rgba(255,255,255,0.1)', borderRadius: '8px', fontSize: '12px' }} />
                    <Legend wrapperStyle={{ fontSize: '11px' }} />
                    <Bar dataKey="Baseline" name={result.baseline.versionTag} fill="#475569" radius={[4, 4, 0, 0]} maxBarSize={28} />
                    <Bar dataKey="Candidate" name={result.candidate.versionTag} fill="#10B981" radius={[4, 4, 0, 0]} maxBarSize={28} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </div>

            <div className="gp-card overflow-hidden">
              <div className="gp-card-header">
                <span className="text-sm font-medium text-white">Metrics Breakdown</span>
              </div>
              <table className="w-full text-left text-xs">
                <thead className="text-slate-500 border-b border-white/[0.06]">
                  <tr>
                    <th className="px-4 py-2.5 font-medium">Metric</th>
                    <th className="px-4 py-2.5 font-medium">{result.baseline.versionTag}</th>
                    <th className="px-4 py-2.5 font-medium">{result.candidate.versionTag}</th>
                    <th className="px-4 py-2.5 font-medium text-right">Delta</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-white/[0.04] font-mono">
                  <Row label="Avg CPU" a={`${result.baseline.avgCpuPercent}%`} b={`${result.candidate.avgCpuPercent}%`} d={`${result.deltas.cpuPercentChange}%`} />
                  <Row label="Avg RAM" a={`${result.baseline.avgMemoryMb} MB`} b={`${result.candidate.avgMemoryMb} MB`} d={`${result.deltas.memoryPercentChange}%`} />
                  <Row label="Avg Latency" a={`${result.baseline.avgResponseTimeMs} ms`} b={`${result.candidate.avgResponseTimeMs} ms`} d={`${result.deltas.avgResponseTimePercentChange}%`} />
                  <Row label="P95 Latency" a={`${result.baseline.p95ResponseTimeMs} ms`} b={`${result.candidate.p95ResponseTimeMs} ms`} d={`${result.deltas.p95ResponseTimePercentChange}%`} />
                  <Row label="Error Rate" a={`${result.baseline.errorRatePercent}%`} b={`${result.candidate.errorRatePercent}%`} d={`${result.deltas.errorRatePointChange} pts`} />
                  <Row label="Availability" a={`${result.baseline.availabilityPercent}%`} b={`${result.candidate.availabilityPercent}%`} d={`${result.deltas.availabilityPointChange} pts`} />
                  <Row label="Build Time" a={`${result.baseline.buildDurationSeconds}s`} b={`${result.candidate.buildDurationSeconds}s`} d={`${result.deltas.buildDurationPercentChange}%`} />
                  <Row label="Est. Carbon / 1k" a={`${result.baseline.estimatedCarbonGco2ePer1kReq} g`} b={`${result.candidate.estimatedCarbonGco2ePer1kReq} g`} d={`${result.deltas.carbonPercentChange}%`} highlight />
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}
    </div>
  );
};

const Row: React.FC<{ label: string; a: string; b: string; d: string; highlight?: boolean }> = ({ label, a, b, d, highlight }) => (
  <tr className={highlight ? 'bg-emerald-500/[0.06] font-semibold' : ''}>
    <td className="px-4 py-2 font-sans text-slate-300">{label}</td>
    <td className="px-4 py-2 text-slate-500">{a}</td>
    <td className="px-4 py-2 text-white">{b}</td>
    <td className="px-4 py-2 text-right text-emerald-400">{d}</td>
  </tr>
);
