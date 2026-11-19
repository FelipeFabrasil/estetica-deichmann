"use client";

import { FormEvent, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { useAuth } from "@/components/AuthProvider";
import { Alert, Button, Field, inputClass } from "@/components/ui";
import type { ApiError } from "@/lib/api";

export default function LoginPage() {
  const { login, user, loading } = useAuth();
  const router = useRouter();
  const [email, setEmail] = useState("dona@esteticadeichmann.com.br");
  const [password, setPassword] = useState("deichmann123");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!loading && user) router.replace("/agenda");
  }, [loading, user, router]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await login(email, password);
      router.replace("/agenda");
    } catch (err) {
      const apiErr = err as ApiError;
      setError(apiErr.message || "Credenciais inválidas");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="min-h-screen grid place-items-center px-4">
      <div className="w-full max-w-md animate-rise">
        <div className="mb-8 text-center">
          <p className="font-display text-4xl md:text-5xl text-[var(--ink)]">
            Estética Deichmann
          </p>
          <p className="mt-3 text-[var(--muted)]">Acesso da dona</p>
        </div>
        <form
          onSubmit={onSubmit}
          className="rounded-xl border border-[var(--line)] bg-[var(--panel)]/90 p-6 shadow-[0_20px_60px_rgba(31,42,36,0.08)] space-y-4"
        >
          <Field label="E-mail">
            <input
              className={inputClass}
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              required
              autoComplete="username"
            />
          </Field>
          <Field label="Senha">
            <input
              className={inputClass}
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
              autoComplete="current-password"
            />
          </Field>
          {error ? <Alert tone="error">{error}</Alert> : null}
          <Button type="submit" className="w-full" disabled={submitting}>
            {submitting ? "Entrando…" : "Entrar"}
          </Button>
        </form>
      </div>
    </div>
  );
}
