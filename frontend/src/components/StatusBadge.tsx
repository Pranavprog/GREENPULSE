import React from 'react';

interface BadgeProps {
  label: string;
  tone?: 'emerald' | 'amber' | 'rose' | 'sky' | 'slate';
}

const DOT_MAP: Record<string, string> = {
  emerald: 'bg-emerald-400',
  amber: 'bg-amber-400',
  rose: 'bg-rose-400',
  sky: 'bg-sky-400',
  slate: 'bg-slate-400',
};

const TEXT_MAP: Record<string, string> = {
  emerald: 'text-emerald-300 bg-emerald-500/[0.08] border-emerald-500/20',
  amber: 'text-amber-300 bg-amber-500/[0.08] border-amber-500/20',
  rose: 'text-rose-300 bg-rose-500/[0.08] border-rose-500/20',
  sky: 'text-sky-300 bg-sky-500/[0.08] border-sky-500/20',
  slate: 'text-slate-300 bg-white/[0.04] border-white/[0.08]',
};

export const StatusBadge: React.FC<BadgeProps> = ({ label, tone = 'slate' }) => (
  <span
    className={`inline-flex items-center gap-1.5 px-2 py-0.5 rounded-md text-[11px] font-medium border whitespace-nowrap ${
      TEXT_MAP[tone] || TEXT_MAP.slate
    }`}
  >
    <span className={`w-1.5 h-1.5 rounded-full shrink-0 ${DOT_MAP[tone] || DOT_MAP.slate}`} />
    {label}
  </span>
);

export function toneForStatus(status: string): 'emerald' | 'amber' | 'rose' | 'sky' | 'slate' {
  const s = (status || '').toUpperCase();
  if (
    [
      'SUCCESS',
      'RUNNING',
      'DEPLOYED',
      'HEALTHY',
      'APPROVED',
      'CONNECTED',
      'OPTIMAL',
      'COMPLETED',
      'SENT',
      'LIVE',
      'LIVE_DOCKER_API',
      'LIVE_DOCKER_CLI',
      'LIVE_JENKINS_API',
      'CANDIDATE_GREENER_AND_RELIABLE',
    ].includes(s)
  ) {
    return 'emerald';
  }
  if (
    [
      'PENDING',
      'PENDING_APPROVAL',
      'AWAITING_APPROVAL',
      'WARNING',
      'NEEDS_OPTIMIZATION',
      'SCHEDULED_LOW_CARBON',
      'LOCAL_DEV_MODE',
      'LOCAL_DEV_LOGGED',
      'JENKINS_SIMULATION',
      'ABORTED',
      'MEDIUM',
    ].includes(s)
  ) {
    return 'amber';
  }
  if (
    [
      'FAILURE',
      'FAILED',
      'REJECTED',
      'CRITICAL',
      'HIGH',
      'DISCONNECTED',
      'STOPPED',
      'ERROR',
      'PERFORMANCE_OR_RELIABILITY_REGRESSION',
    ].includes(s)
  ) {
    return 'rose';
  }
  if (['ROLLED_BACK', 'INFO', 'LOW', 'QUEUED', 'AUTH_REQUIRED', 'CONFIGURED'].includes(s)) {
    return 'sky';
  }
  return 'slate';
}
