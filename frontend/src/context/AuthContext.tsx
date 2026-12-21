import React, { createContext, useContext, useState } from 'react';
import { apiRequest } from '../api/client';

export interface AuthUser {
  userId: number;
  username: string;
  email: string;
  fullName: string;
  role: 'ADMINISTRATOR' | 'DEVOPS_ENGINEER' | 'DEVELOPER' | 'SUSTAINABILITY_ANALYST' | string;
}

interface AuthContextValue {
  user: AuthUser | null;
  token: string | null;
  login: (username: string, password: string) => Promise<void>;
  register: (payload: { username: string; email: string; fullName: string; password: string; role: string }) => Promise<void>;
  logout: () => void;
  hasRole: (...roles: string[]) => boolean;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [token, setToken] = useState<string | null>(() => localStorage.getItem('gp_token'));
  const [user, setUser] = useState<AuthUser | null>(() => {
    const raw = localStorage.getItem('gp_user');
    try {
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  });

  const persist = (data: AuthUser & { token: string }) => {
    localStorage.setItem('gp_token', data.token);
    const u: AuthUser = {
      userId: data.userId,
      username: data.username,
      email: data.email,
      fullName: data.fullName,
      role: data.role,
    };
    localStorage.setItem('gp_user', JSON.stringify(u));
    setToken(data.token);
    setUser(u);
  };

  const login = async (username: string, password: string) => {
    const data = await apiRequest<AuthUser & { token: string }>('/auth/login', {
      method: 'POST',
      body: JSON.stringify({ username, password }),
    });
    persist(data);
  };

  const register = async (payload: { username: string; email: string; fullName: string; password: string; role: string }) => {
    const data = await apiRequest<AuthUser & { token: string }>('/auth/register', {
      method: 'POST',
      body: JSON.stringify(payload),
    });
    persist(data);
  };

  const logout = () => {
    localStorage.removeItem('gp_token');
    localStorage.removeItem('gp_user');
    setToken(null);
    setUser(null);
  };

  const hasRole = (...roles: string[]) => {
    if (!user) return false;
    return roles.includes(user.role);
  };

  return (
    <AuthContext.Provider value={{ user, token, login, register, logout, hasRole }}>
      {children}
    </AuthContext.Provider>
  );
};

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
