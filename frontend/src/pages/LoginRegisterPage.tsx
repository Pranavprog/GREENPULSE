import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { AlertCircle, Leaf } from 'lucide-react';
import { useAuth } from '../context/AuthContext';

export const LoginRegisterPage: React.FC = () => {
  const { login, register } = useAuth();
  const navigate = useNavigate();
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [username, setUsername] = useState('admin');
  const [password, setPassword] = useState('Admin@123');
  const [email, setEmail] = useState('');
  const [fullName, setFullName] = useState('');
  const [role, setRole] = useState('DEVELOPER');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      if (mode === 'login') {
        await login(username, password);
      } else {
        await register({ username, email, fullName, password, role });
      }
      navigate('/');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Authentication failed');
    } finally {
      setLoading(false);
    }
  };

  const quickFill = (u: string, p: string) => {
    setMode('login');
    setUsername(u);
    setPassword(p);
    setError(null);
  };

  return (
    <div className="min-h-screen bg-[#090C0B] flex items-center justify-center p-5">
      <div className="w-full max-w-sm space-y-6">
        <div className="text-center space-y-2">
          <div className="w-10 h-10 rounded-xl bg-emerald-600/90 flex items-center justify-center mx-auto">
            <Leaf className="w-5 h-5 text-white" />
          </div>
          <h1 className="text-lg font-semibold tracking-wide text-white">GREENPULSE</h1>
          <p className="text-xs text-slate-400">Build Smarter. Deploy Greener.</p>
        </div>

        <div className="gp-card p-6 space-y-5">
          <div className="gp-tabs w-full grid grid-cols-2">
            <button
              type="button"
              onClick={() => { setMode('login'); setError(null); }}
              className={mode === 'login' ? 'gp-tab-active' : 'gp-tab'}
            >
              Sign in
            </button>
            <button
              type="button"
              onClick={() => { setMode('register'); setError(null); }}
              className={mode === 'register' ? 'gp-tab-active' : 'gp-tab'}
            >
              Register
            </button>
          </div>

          {error && (
            <div className="p-2.5 rounded-lg bg-rose-500/10 border border-rose-500/25 text-rose-300 text-xs flex items-center gap-2">
              <AlertCircle className="w-3.5 h-3.5 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-3.5">
            <div>
              <label className="block text-xs text-slate-400 mb-1">Username</label>
              <input className="gp-input" value={username} onChange={(e) => setUsername(e.target.value)} required />
            </div>

            {mode === 'register' && (
              <>
                <div>
                  <label className="block text-xs text-slate-400 mb-1">Full Name</label>
                  <input className="gp-input" value={fullName} onChange={(e) => setFullName(e.target.value)} required />
                </div>
                <div>
                  <label className="block text-xs text-slate-400 mb-1">Email</label>
                  <input type="email" className="gp-input" value={email} onChange={(e) => setEmail(e.target.value)} required />
                </div>
                <div>
                  <label className="block text-xs text-slate-400 mb-1">Role</label>
                  <select className="gp-input" value={role} onChange={(e) => setRole(e.target.value)}>
                    <option value="DEVELOPER">Developer</option>
                    <option value="DEVOPS_ENGINEER">DevOps Engineer</option>
                    <option value="SUSTAINABILITY_ANALYST">Sustainability Analyst</option>
                    <option value="ADMINISTRATOR">Administrator</option>
                  </select>
                </div>
              </>
            )}

            <div>
              <label className="block text-xs text-slate-400 mb-1">Password</label>
              <input type="password" className="gp-input" value={password} onChange={(e) => setPassword(e.target.value)} required />
            </div>

            <button type="submit" disabled={loading} className="gp-btn-primary w-full py-2.5 text-sm">
              {loading ? 'Signing in...' : mode === 'login' ? 'Sign in' : 'Create account'}
            </button>
          </form>
        </div>

        <div className="space-y-2 text-center">
          <div className="text-[11px] text-slate-500">Quick demo accounts</div>
          <div className="flex flex-wrap justify-center gap-1.5">
            {[
              { label: 'Admin', u: 'admin', p: 'Admin@123' },
              { label: 'DevOps', u: 'devops', p: 'Devops@123' },
              { label: 'Developer', u: 'developer', p: 'Dev@1234' },
              { label: 'Analyst', u: 'analyst', p: 'Green@123' },
            ].map((acc) => (
              <button
                key={acc.label}
                type="button"
                onClick={() => quickFill(acc.u, acc.p)}
                className="px-2.5 py-1 rounded-md text-[11px] text-slate-400 hover:text-emerald-300 bg-white/[0.03] hover:bg-white/[0.06] border border-white/[0.06] transition-colors"
              >
                {acc.label}
              </button>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
};
