"use client";

import { FormEvent, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { BrandMark } from "@/components/BrandMark";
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
    if (!loading && user) router.replace("/");
  }, [loading, user, router]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await login(email, password);
      router.replace("/");
    } catch (err) {
      const apiErr = err as ApiError;
      setError(apiErr.message || "Credenciais inválidas");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="relative min-h-screen grid place-items-center overflow-hidden px-4 py-10">
      <div
        aria-hidden
        className="pointer-events-none absolute inset-0 -z-10"
        style={{
          background:
            "radial-gradient(circle at 50% 18%, #f7e9de 0%, #f7e9de 28%, transparent 58%), linear-gradient(180deg, #fbf4ed 0%, #f2e2d6 100%)",
        }}
      />
      <div className="w-full max-w-md animate-rise">
        <div className="mb-8 flex flex-col items-center text-center">
          <BrandMark href={null} size="login" className="animate-brand" />
          <p className="mt-5 text-[11px] font-medium uppercase tracking-[0.28em] text-[var(--ink)]">
            Esteta Cosmetóloga
          </p>
          <p className="mt-2 text-sm text-[var(--muted)]">· @esteticadeichmann ·</p>
          <p className="mt-4 text-base text-[var(--muted)]">Acesso da dona</p>
        </div>
        <form
          onSubmit={onSubmit}
          className="space-y-4 rounded-2xl border border-[var(--line)] bg-[var(--panel)]/95 p-6 shadow-[0_24px_60px_-28px_rgba(51,51,51,0.28)]"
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
