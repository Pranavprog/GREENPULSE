import React, { useEffect, useState } from 'react';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { Zap } from 'lucide-react';
import { apiRequest } from '../api/client';
import { StatusBadge } from '../components/StatusBadge';

interface Methodology {
  version: string;
  name: string;
  cpuIdleWattsPerVcpu: number;
  cpuMaxWattsPerVcpu: number;
  memoryWattsPerGb: number;
  defaultPue: number;
  includePue: boolean;
  defaultRegion: string;
}

interface IntensityRecord {
  id: number;
  regionCode: string;
  regionName: string;
  intensityGco2PerKwh: number;
}

interface EstimateItem {
  id: number;
  applicationName: string;
  sourceType: string;
  regionCode: string;
  carbonIntensityGco2PerKwh: number;
  electricityKwh: number;
  carbonEmissionsGco2e: number;
  methodologyVersion: string;
}

interface CalcResult {
  estimatedCpuPowerWatts: number;
  estimatedMemoryPowerWatts: number;
  totalAveragePowerWatts: number;
  estimatedElectricityKwh: number;
  estimatedCarbonGco2e: number;
  assumptionsSummary: string;
}

export const CarbonAnalyticsPage: React.FC = () => {
  const [tab, setTab] = useState<'estimator' | 'ledger'>('estimator');
  const [methodology, setMethodology] = useState<Methodology | null>(null);
  const [intensities, setIntensities] = useState<IntensityRecord[]>([]);
  const [estimates, setEstimates] = useState<EstimateItem[]>([]);
  const [calcResult, setCalcResult] = useState<CalcResult | null>(null);

  const [sim, setSim] = useState({
    sourceType: 'INTERACTIVE_ESTIMATION',
    cpuUtilizationPercent: 45,
    allocatedVcpus: 2,
    allocatedMemoryGb: 4,
    runtimeSeconds: 3600,
    regionCode: 'IN-SOUTH',
    applyPue: true,
  });

  const load = async () => {
    const [m, ci, est] = await Promise.all([
      apiRequest<Methodology>('/carbon/methodology'),
      apiRequest<IntensityRecord[]>('/carbon/intensity'),
      apiRequest<EstimateItem[]>('/carbon/estimates'),
    ]);
    setMethodology(m);
    setIntensities(ci);
    setEstimates(est);
  };

  useEffect(() => {
    load();
  }, []);

  const handleCalculate = async (e: React.FormEvent) => {
    e.preventDefault();
    const res = await apiRequest<CalcResult>('/carbon/calculate', {
      method: 'POST',
      body: JSON.stringify(sim),
    });
    setCalcResult(res);
    await load();
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold text-white tracking-tight">Carbon Analytics</h1>
          <p className="text-xs text-slate-400 mt-0.5">
            {methodology
              ? `${methodology.version} · CPU ${methodology.cpuIdleWattsPerVcpu}–${methodology.cpuMaxWattsPerVcpu}W/vCPU · RAM ${methodology.memoryWattsPerGb}W/GB · PUE ${methodology.defaultPue}`
              : 'Modeled electricity and carbon estimation workbench.'}
          </p>
        </div>
        <div className="gp-tabs">
          <button onClick={() => setTab('estimator')} className={tab === 'estimator' ? 'gp-tab-active' : 'gp-tab'}>
            Estimator &amp; Grid
          </button>
          <button onClick={() => setTab('ledger')} className={tab === 'ledger' ? 'gp-tab-active' : 'gp-tab'}>
            Audit Ledger ({estimates.length})
          </button>
        </div>
      </div>

      {tab === 'estimator' ? (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
          <div className="gp-card p-5 space-y-4">
            <h2 className="text-sm font-medium text-white">Carbon &amp; Energy Calculator</h2>
            <form onSubmit={handleCalculate} className="grid grid-cols-2 gap-3 text-xs">
              <div>
                <label className="block text-slate-400 mb-1">CPU Utilization (%)</label>
                <input type="number" className="gp-input" value={sim.cpuUtilizationPercent} onChange={(e) => setSim({ ...sim, cpuUtilizationPercent: Number(e.target.value) })} min={0} max={100} />
              </div>
              <div>
                <label className="block text-slate-400 mb-1">Allocated vCPUs</label>
                <input type="number" step="0.5" className="gp-input" value={sim.allocatedVcpus} onChange={(e) => setSim({ ...sim, allocatedVcpus: Number(e.target.value) })} min={0.5} />
              </div>
              <div>
                <label className="block text-slate-400 mb-1">Memory (GB)</label>
                <input type="number" step="0.5" className="gp-input" value={sim.allocatedMemoryGb} onChange={(e) => setSim({ ...sim, allocatedMemoryGb: Number(e.target.value) })} min={0.25} />
              </div>
              <div>
                <label className="block text-slate-400 mb-1">Runtime (seconds)</label>
                <input type="number" className="gp-input" value={sim.runtimeSeconds} onChange={(e) => setSim({ ...sim, runtimeSeconds: Number(e.target.value) })} min={1} />
              </div>
              <div>
                <label className="block text-slate-400 mb-1">Grid Region</label>
                <select className="gp-input" value={sim.regionCode} onChange={(e) => setSim({ ...sim, regionCode: e.target.value })}>
                  {Array.from(new Set(intensities.map((i) => i.regionCode))).map((rc) => (
                    <option key={rc} value={rc}>{rc}</option>
                  ))}
                </select>
              </div>
              <div className="flex items-end pb-2">
                <label className="flex items-center gap-2 text-slate-300 cursor-pointer">
                  <input type="checkbox" checked={sim.applyPue} onChange={(e) => setSim({ ...sim, applyPue: e.target.checked })} className="accent-emerald-500" />
                  Apply PUE (1x)
                </label>
              </div>
              <div className="col-span-2 pt-1">
                <button type="submit" className="gp-btn-primary w-full py-2.5">
                  <Zap className="w-3.5 h-3.5" /> Calculate &amp; Save Estimate
                </button>
              </div>
            </form>

            {calcResult && (
              <div className="p-4 rounded-lg bg-emerald-500/[0.07] border border-emerald-500/20 space-y-2 text-xs font-mono">
                <div className="flex justify-between">
                  <span className="text-slate-400">Est. Power</span>
                  <span className="text-slate-200">{calcResult.totalAveragePowerWatts.toFixed(2)} W</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-400">Est. Electricity</span>
                  <span className="text-emerald-300">{calcResult.estimatedElectricityKwh.toFixed(6)} kWh</span>
                </div>
                <div className="flex justify-between text-sm font-semibold pt-1 border-t border-white/[0.06]">
                  <span className="text-slate-200 font-sans">Estimated Carbon</span>
                  <span className="text-emerald-400">{calcResult.estimatedCarbonGco2e.toFixed(4)} gCO2e</span>
                </div>
              </div>
            )}
          </div>

          <div className="gp-card">
            <div className="gp-card-header">
              <h2 className="text-sm font-medium text-white">Regional Grid Intensity (gCO2e/kWh)</h2>
            </div>
            <div className="p-5 h-80">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={intensities} layout="vertical">
                  <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.05)" />
                  <XAxis type="number" stroke="#64748B" fontSize={11} tickLine={false} axisLine={false} />
                  <YAxis dataKey="regionName" type="category" stroke="#94A3B8" fontSize={10} width={155} tickLine={false} axisLine={false} />
                  <Tooltip contentStyle={{ backgroundColor: '#0F1412', border: '1px solid rgba(255,255,255,0.1)', borderRadius: '8px', fontSize: '12px' }} />
                  <Bar dataKey="intensityGco2PerKwh" name="gCO2e/kWh" fill="#10B981" radius={[0, 4, 4, 0]} maxBarSize={20} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </div>
        </div>
      ) : (
        <div className="gp-card overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="text-slate-500 border-b border-white/[0.06]">
                <tr>
                  <th className="px-5 py-3 font-medium">ID</th>
                  <th className="px-4 py-3 font-medium">Application</th>
                  <th className="px-4 py-3 font-medium">Source</th>
                  <th className="px-4 py-3 font-medium">Region</th>
                  <th className="px-4 py-3 font-medium">Energy</th>
                  <th className="px-4 py-3 font-medium text-right">Est. Carbon</th>
                  <th className="px-5 py-3 font-medium text-right">Model</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-white/[0.04] font-mono">
                {estimates.slice(0, 30).map((e) => (
                  <tr key={e.id} className="hover:bg-white/[0.02]">
                    <td className="px-5 py-2.5 text-slate-500">#{e.id}</td>
                    <td className="px-4 py-2.5 font-sans text-white">{e.applicationName}</td>
                    <td className="px-4 py-2.5 text-slate-400">{e.sourceType}</td>
                    <td className="px-4 py-2.5 text-slate-400">{e.regionCode}</td>
                    <td className="px-4 py-2.5 text-slate-300">{e.electricityKwh.toFixed(5)} kWh</td>
                    <td className="px-4 py-2.5 text-right text-emerald-400">{e.carbonEmissionsGco2e.toFixed(3)} g</td>
                    <td className="px-5 py-2.5 text-right"><StatusBadge label={e.methodologyVersion} tone="slate" /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      <p className="text-[11px] text-slate-500">
        Estimates are computed from measured utilization via documented hardware coefficients (E = P × t / 1000; CO2e = E × grid intensity) and retain all inputs for auditability.
      </p>
    </div>
  );
};
