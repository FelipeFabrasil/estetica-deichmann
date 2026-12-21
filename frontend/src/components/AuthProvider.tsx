"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
} from "react";
import { api, setToken } from "@/lib/api";

type User = { id: string; name: string; username: string };

type AuthContextValue = {
  user: User | null;
  loading: boolean;
  login: (username: string, password: string) => Promise<void>;
  setupPassword: (username: string, inviteCode: string, password: string) => Promise<void>;
  resetPassword: (username: string, resetCode: string, password: string) => Promise<void>;
  checkPasswordStatus: (username: string) => Promise<boolean>;
  logout: () => void;
};

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const token = typeof window !== "undefined" ? localStorage.getItem("ed_token") : null;
    if (!token) {
      setLoading(false);
      return;
    }
    api<{ id: string; name: string; username: string }>("/api/auth/me")
      .then((me) => setUser(me))
      .catch(() => {
        setToken(null);
        setUser(null);
      })
      .finally(() => setLoading(false));
  }, []);

  const applySession = useCallback(async (token: string, name: string, username: string) => {
    setToken(token);
    setUser({ id: "", name, username });
    const me = await api<{ id: string; name: string; username: string }>("/api/auth/me");
    setUser(me);
  }, []);

  const login = useCallback(
    async (username: string, password: string) => {
      const res = await api<{ token: string; name: string; username: string }>(
        "/api/auth/login",
        { method: "POST", body: JSON.stringify({ username, password }) },
      );
      await applySession(res.token, res.name, res.username);
    },
    [applySession],
  );

  const setupPassword = useCallback(
    async (username: string, inviteCode: string, password: string) => {
      const res = await api<{ token: string; name: string; username: string }>(
        "/api/auth/setup-password",
        {
          method: "POST",
          body: JSON.stringify({ username, inviteCode, password }),
        },
      );
      await applySession(res.token, res.name, res.username);
    },
    [applySession],
  );

  const resetPassword = useCallback(
    async (username: string, resetCode: string, password: string) => {
      const res = await api<{ token: string; name: string; username: string }>(
        "/api/auth/reset-password",
        {
          method: "POST",
          body: JSON.stringify({ username, resetCode, password }),
        },
      );
      await applySession(res.token, res.name, res.username);
    },
    [applySession],
  );

  const checkPasswordStatus = useCallback(async (username: string) => {
    const res = await api<{ needsPasswordSetup: boolean }>(
      `/api/auth/status?username=${encodeURIComponent(username.trim())}`,
    );
    return res.needsPasswordSetup;
  }, []);

  const logout = useCallback(() => {
    setToken(null);
    setUser(null);
    window.location.href = "/login";
  }, []);

  const value = useMemo(
    () => ({ user, loading, login, setupPassword, resetPassword, checkPasswordStatus, logout }),
    [user, loading, login, setupPassword, resetPassword, checkPasswordStatus, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth fora do AuthProvider");
  return ctx;
}
