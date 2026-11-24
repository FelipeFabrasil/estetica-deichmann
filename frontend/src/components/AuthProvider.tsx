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

type User = { id: string; name: string; email: string };

type AuthContextValue = {
  user: User | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<void>;
  setupPassword: (email: string, inviteCode: string, password: string) => Promise<void>;
  checkPasswordStatus: (email: string) => Promise<boolean>;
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
    api<{ id: string; name: string; email: string }>("/api/auth/me")
      .then((me) => setUser(me))
      .catch(() => {
        setToken(null);
        setUser(null);
      })
      .finally(() => setLoading(false));
  }, []);

  const applySession = useCallback(async (token: string, name: string, email: string) => {
    setToken(token);
    setUser({ id: "", name, email });
    const me = await api<{ id: string; name: string; email: string }>("/api/auth/me");
    setUser(me);
  }, []);

  const login = useCallback(
    async (email: string, password: string) => {
      const res = await api<{ token: string; name: string; email: string }>(
        "/api/auth/login",
        { method: "POST", body: JSON.stringify({ email, password }) },
      );
      await applySession(res.token, res.name, res.email);
    },
    [applySession],
  );

  const setupPassword = useCallback(
    async (email: string, inviteCode: string, password: string) => {
      const res = await api<{ token: string; name: string; email: string }>(
        "/api/auth/setup-password",
        {
          method: "POST",
          body: JSON.stringify({ email, inviteCode, password }),
        },
      );
      await applySession(res.token, res.name, res.email);
    },
    [applySession],
  );

  const checkPasswordStatus = useCallback(async (email: string) => {
    const res = await api<{ needsPasswordSetup: boolean }>(
      `/api/auth/status?email=${encodeURIComponent(email.trim())}`,
    );
    return res.needsPasswordSetup;
  }, []);

  const logout = useCallback(() => {
    setToken(null);
    setUser(null);
    window.location.href = "/login";
  }, []);

  const value = useMemo(
    () => ({ user, loading, login, setupPassword, checkPasswordStatus, logout }),
    [user, loading, login, setupPassword, checkPasswordStatus, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth fora do AuthProvider");
  return ctx;
}
