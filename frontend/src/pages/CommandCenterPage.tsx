import React, { useEffect, useState } from 'react';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { RefreshCw } from 'lucide-react';
import { apiRequest } from '../api/client';
import { StatusBadge, toneForStatus } from '../components/StatusBadge';

interface DashboardSummary {
  kpis: {
    totalApplications: number;
    totalContainers: number;
    runningContainers: number;
    totalBuilds: number;
    totalDeployments: number;
    estimatedElectricityKwh: number;
    estimatedCarbonGco2e: number;
    carbonPerBuildGco2e: number;
    carbonPerDeploymentGco2e: number;
    avgCpuUtilizationPercent: number;
    avgMemoryUtilizationPercent: number;
    optimizationOpportunities: number;
    estimatedEmissionsAvoidedGco2e: number;
    potentialMonthlySavingsGco2e: number;
    latestDeploymentStatus: string;
    latestDeploymentApp: string;
    methodologyVersion: string;
  };
  dailySeries: Array<{ date: string; energyKwh: number; carbonGco2e: number }>;
  monthlyTrend: Array<{ month: string; energyKwh: number; carbonGco2e: number }>;
  resourceTrend: Array<{ date: string; cpuPercent: number; memoryPercent: number; memoryUsageMb: number }>;
  applicationCarbonComparison: Array<{ application: string; energyKwh: number; carbonGco2e: number }>;
  beforeAfterOptimization: Array<{
    optimization: string;
    category: string;
    beforeCarbonGco2e: number;
    afterCarbonGco2e: number;
    estimatedAvoidedGco2e: number;
  }>;
  dataTransparencyNote: string;
}

const TOOLTIP_STYLE = {
  backgroundColor: '#0F1412',
  border: '1px solid rgba(255,255,255,0.1)',
  borderRadius: '8px',
  color: '#E5ECE8',
  fontSize: '12px',
};

export const CommandCenterPage: React.FC = () => {
  const [data, setData] = useState<DashboardSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [tab, setTab] = useState<'carbon' | 'resources' | 'savings'>('carbon');

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await apiRequest<DashboardSummary>('/dashboard/summary');
      setData(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load dashboard');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  if (loading && !data) {
    return <div className="text-slate-500 text-xs py-16 text-center">Loading Command Center...</div>;
  }

  if (error || !data) {
    return <div className="gp-card p-5 text-rose-300 text-xs">{error}</div>;
  }

  const { kpis } = data;

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold text-white tracking-tight">Command Center</h1>
          <p className="text-xs text-slate-400 mt-0.5">Live sustainability overview across builds, containers, and deployments.</p>
        </div>
        <button onClick={load} className="gp-btn-secondary">
          <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
          Refresh
        </button>
      </div>

      {/* Clean 4-Metric Primary Strip */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <MetricCard
          label="Estimated Carbon"
          value={`${kpis.estimatedCarbonGco2e.toFixed(1)}`}
          unit="gCO2e"
          sub={`${kpis.carbonPerBuildGco2e} g / build · ${kpis.carbonPerDeploymentGco2e} g / deploy`}
        />
        <MetricCard
          label="Estimated Energy"
          value={`${kpis.estimatedElectricityKwh.toFixed(3)}`}
          unit="kWh"
          sub={`Model ${kpis.methodologyVersion}`}
        />
        <MetricCard
          label="Avoided Emissions"
          value={`${kpis.estimatedEmissionsAvoidedGco2e.toFixed(1)}`}
          unit="gCO2e"
          sub="Workload-normalized outcomes"
          accent
        />
        <MetricCard
          label="Open Optimizations"
          value={`${kpis.optimizationOpportunities}`}
          unit="items"
          sub={`~${kpis.potentialMonthlySavingsGco2e.toFixed(0)} gCO2e/mo potential`}
        />
      </div>

      {/* Compact Operational Pulse Bar */}
      <div className="gp-card px-5 py-3 flex flex-wrap items-center justify-between gap-4 text-xs">
        <div className="flex flex-wrap items-center gap-x-6 gap-y-2 text-slate-400">
          <span>
            Apps <strong className="text-white font-mono ml-1">{kpis.totalApplications}</strong>
          </span>
          <span>
            Containers <strong className="text-white font-mono ml-1">{kpis.runningContainers}/{kpis.totalContainers}</strong>
          </span>
          <span>
            Builds <strong className="text-white font-mono ml-1">{kpis.totalBuilds}</strong>
          </span>
          <span>
            Avg CPU <strong className="text-white font-mono ml-1">{kpis.avgCpuUtilizationPercent}%</strong>
          </span>
          <span>
            Avg Mem <strong className="text-white font-mono ml-1">{kpis.avgMemoryUtilizationPercent}%</strong>
          </span>
        </div>
        <div className="flex items-center gap-2">
          <span className="text-slate-500">Latest deploy:</span>
          <span className="text-slate-200 font-medium">{kpis.latestDeploymentApp}</span>
          <StatusBadge label={kpis.latestDeploymentStatus} tone={toneForStatus(kpis.latestDeploymentStatus)} />
        </div>
      </div>

      {/* Focused Tabbed Analytics (2 spacious charts per tab instead of 6 cramped charts) */}
      <div className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="gp-tabs">
            <button onClick={() => setTab('carbon')} className={tab === 'carbon' ? 'gp-tab-active' : 'gp-tab'}>
              Carbon &amp; Energy
            </button>
            <button onClick={() => setTab('resources')} className={tab === 'resources' ? 'gp-tab-active' : 'gp-tab'}>
              Resources &amp; Monthly
            </button>
            <button onClick={() => setTab('savings')} className={tab === 'savings' ? 'gp-tab-active' : 'gp-tab'}>
              Apps &amp; Savings
            </button>
          </div>
          <span className="text-[11px] text-slate-500">Measured telemetry + {kpis.methodologyVersion} estimates</span>
        </div>

        {tab === 'carbon' && (
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
            <ChartCard title="Daily Estimated Energy (kWh)" subtitle="Modeled from runtime & utilization">
              <ResponsiveContainer width="100%" height="100%">
                <AreaChart data={data.dailySeries}>
                  <defs>
                    <linearGradient id="gpEnergy" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="5%" stopColor="#10B981" stopOpacity={0.28} />
                      <stop offset="95%" stopColor="#10B981" stopOpacity={0} />
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.05)" />
                  <XAxis dataKey="date" stroke="#64748B" fontSize={11} tickLine={false} axisLine={false} />
                  <YAxis stroke="#64748B" fontSize={11} tickLine={false} axisLine={false} />
                  <Tooltip contentStyle={TOOLTIP_STYLE} />
                  <Area type="monotone" dataKey="energyKwh" name="kWh" stroke="#10B981" fill="url(#gpEnergy)" strokeWidth={2} />
                </AreaChart>
              </ResponsiveContainer>
            </ChartCard>

            <ChartCard title="Weekly Carbon Footprint (gCO2e)" subtitle="Daily emissions by regional intensity">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={data.dailySeries}>
                  <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.05)" />
                  <XAxis dataKey="date" stroke="#64748B" fontSize={11} tickLine={false} axisLine={false} />
                  <YAxis stroke="#64748B" fontSize={11} tickLine={false} axisLine={false} />
                  <Tooltip contentStyle={TOOLTIP_STYLE} />
                  <Bar dataKey="carbonGco2e" name="gCO2e" fill="#10B981" radius={[4, 4, 0, 0]} maxBarSize={36} />
                </BarChart>
              </ResponsiveContainer>
            </ChartCard>
          </div>
        )}

        {tab === 'resources' && (
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
            <ChartCard title="CPU & Memory Utilization (%)" subtitle="Measured container telemetry">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={data.resourceTrend}>
                  <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.05)" />
                  <XAxis dataKey="date" stroke="#64748B" fontSize={11} tickLine={false} axisLine={false} />
                  <YAxis stroke="#64748B" fontSize={11} unit="%" tickLine={false} axisLine={false} />
                  <Tooltip contentStyle={TOOLTIP_STYLE} />
                  <Legend wrapperStyle={{ fontSize: '11px' }} />
                  <Line type="monotone" dataKey="cpuPercent" name="CPU %" stroke="#10B981" strokeWidth={2} dot={false} />
                  <Line type="monotone" dataKey="memoryPercent" name="Memory %" stroke="#38BDF8" strokeWidth={2} dot={false} />
                </LineChart>
              </ResponsiveContainer>
            </ChartCard>

            <ChartCard title="Monthly Emissions Trend (gCO2e)" subtitle="Monthly modeled carbon roll-up">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={data.monthlyTrend}>
                  <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.05)" />
                  <XAxis dataKey="month" stroke="#64748B" fontSize={11} tickLine={false} axisLine={false} />
                  <YAxis stroke="#64748B" fontSize={11} tickLine={false} axisLine={false} />
                  <Tooltip contentStyle={TOOLTIP_STYLE} />
                  <Bar dataKey="carbonGco2e" name="gCO2e" fill="#34D399" radius={[4, 4, 0, 0]} maxBarSize={48} />
                </BarChart>
              </ResponsiveContainer>
            </ChartCard>
          </div>
        )}

        {tab === 'savings' && (
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
            <ChartCard title="Application Carbon Breakdown (gCO2e)" subtitle="Cumulative modeled emissions per service">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={data.applicationCarbonComparison} layout="vertical">
                  <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.05)" />
                  <XAxis type="number" stroke="#64748B" fontSize={11} tickLine={false} axisLine={false} />
                  <YAxis dataKey="application" type="category" stroke="#94A3B8" fontSize={11} width={120} tickLine={false} axisLine={false} />
                  <Tooltip contentStyle={TOOLTIP_STYLE} />
                  <Bar dataKey="carbonGco2e" name="gCO2e" fill="#059669" radius={[0, 4, 4, 0]} maxBarSize={26} />
                </BarChart>
              </ResponsiveContainer>
            </ChartCard>

            <ChartCard title="Before vs After Optimization (gCO2e / 30d)" subtitle="Workload-normalized estimated impact">
              {data.beforeAfterOptimization.length === 0 ? (
                <div className="h-full flex items-center justify-center text-xs text-slate-500">
                  Apply optimizations to view before-and-after savings.
                </div>
              ) : (
                <ResponsiveContainer width="100%" height="100%">
                  <BarChart data={data.beforeAfterOptimization}>
                    <CartesianGrid strokeDasharray="3 3" stroke="rgba(255,255,255,0.05)" />
                    <XAxis dataKey="optimization" stroke="#64748B" fontSize={11} tickLine={false} axisLine={false} />
                    <YAxis stroke="#64748B" fontSize={11} tickLine={false} axisLine={false} />
                    <Tooltip contentStyle={TOOLTIP_STYLE} />
                    <Legend wrapperStyle={{ fontSize: '11px' }} />
                    <Bar dataKey="beforeCarbonGco2e" name="Before" fill="#475569" radius={[4, 4, 0, 0]} maxBarSize={32} />
                    <Bar dataKey="afterCarbonGco2e" name="After" fill="#10B981" radius={[4, 4, 0, 0]} maxBarSize={32} />
                  </BarChart>
                </ResponsiveContainer>
              )}
            </ChartCard>
          </div>
        )}
      </div>

      {/* Quiet Footnote */}
      <p className="text-[11px] text-slate-500 leading-relaxed">{data.dataTransparencyNote}</p>
    </div>
  );
};

const MetricCard: React.FC<{ label: string; value: string; unit: string; sub: string; accent?: boolean }> = ({
  label,
  value,
  unit,
  sub,
  accent,
}) => (
  <div className={`gp-card p-5 ${accent ? 'border-emerald-500/25' : ''}`}>
    <div className="text-xs text-slate-400">{label}</div>
    <div className="mt-2 flex items-baseline gap-1.5">
      <span className={`text-2xl font-semibold tracking-tight font-mono ${accent ? 'text-emerald-400' : 'text-white'}`}>
        {value}
      </span>
      <span className="text-xs text-slate-500">{unit}</span>
    </div>
    <div className="text-[11px] text-slate-500 mt-1.5 truncate">{sub}</div>
  </div>
);

const ChartCard: React.FC<{ title: string; subtitle: string; children: React.ReactNode }> = ({
  title,
  subtitle,
  children,
}) => (
  <div className="gp-card">
    <div className="gp-card-header">
      <div>
        <h2 className="text-sm font-medium text-white">{title}</h2>
        <p className="text-[11px] text-slate-500">{subtitle}</p>
      </div>
    </div>
    <div className="p-5 h-72">{children}</div>
  </div>
);
