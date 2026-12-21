import React, { useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  Activity,
  BarChart3,
  Bell,
  Box,
  FileSpreadsheet,
  GitBranch,
  GitCompare,
  Leaf,
  LogOut,
  Menu,
  Rocket,
  Settings,
  Sparkles,
  X,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';

const NAV_GROUPS: Array<{
  label: string;
  items: Array<{ to: string; label: string; icon: React.FC<{ className?: string }>; end?: boolean }>;
}> = [
  {
    label: 'Overview',
    items: [{ to: '/', label: 'Command Center', icon: Activity, end: true }],
  },
  {
    label: 'Operations',
    items: [
      { to: '/pipelines', label: 'Pipelines', icon: GitBranch },
      { to: '/docker', label: 'Docker', icon: Box },
      { to: '/deployments', label: 'Deployments', icon: Rocket },
    ],
  },
  {
    label: 'Sustainability',
    items: [
      { to: '/analytics', label: 'Carbon Analytics', icon: BarChart3 },
      { to: '/optimizations', label: 'Optimizations', icon: Sparkles },
      { to: '/comparison', label: 'Release Compare', icon: GitCompare },
      { to: '/reports', label: 'Reports', icon: FileSpreadsheet },
    ],
  },
  {
    label: 'System',
    items: [
      { to: '/slack', label: 'Slack Alerts', icon: Bell },
      { to: '/settings', label: 'Settings', icon: Settings },
    ],
  },
];

export const Layout: React.FC = () => {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = useState(false);

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  return (
    <div className="min-h-screen bg-[#090C0B] text-slate-100 flex">
      {/* Mobile Backdrop */}
      {mobileOpen && (
        <div
          onClick={() => setMobileOpen(false)}
          className="fixed inset-0 bg-black/60 backdrop-blur-xs z-30 lg:hidden"
        />
      )}

      {/* Minimal Sidebar */}
      <aside
        className={`fixed inset-y-0 left-0 z-40 w-56 bg-[#0B0F0E] border-r border-white/[0.06] flex flex-col transition-transform lg:translate-x-0 lg:static ${
          mobileOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <div className="h-14 px-4 flex items-center justify-between border-b border-white/[0.06]">
          <div className="flex items-center gap-2.5">
            <div className="w-7 h-7 rounded-lg bg-emerald-600/90 flex items-center justify-center">
              <Leaf className="w-4 h-4 text-white" />
            </div>
            <span className="font-semibold tracking-wide text-sm text-white">GREENPULSE</span>
          </div>
          <button onClick={() => setMobileOpen(false)} className="lg:hidden text-slate-400 hover:text-white">
            <X className="w-4 h-4" />
          </button>
        </div>

        <nav className="flex-1 px-3 py-4 space-y-5 overflow-y-auto">
          {NAV_GROUPS.map((group) => (
            <div key={group.label}>
              <div className="px-2.5 mb-1.5 text-[10px] font-medium uppercase tracking-widest text-slate-500">
                {group.label}
              </div>
              <div className="space-y-0.5">
                {group.items.map((item) => {
                  const Icon = item.icon;
                  return (
                    <NavLink
                      key={item.to}
                      to={item.to}
                      end={item.end}
                      onClick={() => setMobileOpen(false)}
                      className={({ isActive }) =>
                        `flex items-center gap-2.5 px-2.5 py-2 rounded-lg text-[13px] font-medium transition-colors ${
                          isActive
                            ? 'bg-emerald-500/[0.12] text-emerald-300'
                            : 'text-slate-400 hover:text-slate-100 hover:bg-white/[0.04]'
                        }`
                      }
                    >
                      <Icon className="w-4 h-4 shrink-0 opacity-85" />
                      <span>{item.label}</span>
                    </NavLink>
                  );
                })}
              </div>
            </div>
          ))}
        </nav>

        <div className="p-3 border-t border-white/[0.06] flex items-center justify-between gap-2">
          <div className="min-w-0 px-1">
            <div className="text-xs font-medium text-slate-200 truncate">{user?.username}</div>
            <div className="text-[10px] text-slate-500 truncate">{user?.role?.replace(/_/g, ' ')}</div>
          </div>
          <button
            onClick={handleLogout}
            title="Sign out"
            className="p-1.5 rounded-md text-slate-500 hover:text-rose-300 hover:bg-white/[0.05] transition-colors"
          >
            <LogOut className="w-4 h-4" />
          </button>
        </div>
      </aside>

      {/* Main Content */}
      <div className="flex-1 flex flex-col min-w-0">
        <header className="h-12 lg:hidden px-4 border-b border-white/[0.06] flex items-center justify-between bg-[#0B0F0E]">
          <button onClick={() => setMobileOpen(true)} className="p-1.5 rounded-md text-slate-300 hover:bg-white/[0.05]">
            <Menu className="w-5 h-5" />
          </button>
          <span className="text-xs font-semibold tracking-wider text-white">GREENPULSE</span>
          <span className="w-6" />
        </header>

        <main className="flex-1 px-5 py-6 lg:px-10 lg:py-8 max-w-6xl w-full mx-auto">
          <Outlet />
        </main>
      </div>
    </div>
  );
};
