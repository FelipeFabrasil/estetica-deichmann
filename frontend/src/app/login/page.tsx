"use client";

import { FormEvent, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { BrandMark } from "@/components/BrandMark";
import { useAuth } from "@/components/AuthProvider";
import { Alert, Button, Field, inputClass } from "@/components/ui";
import type { ApiError } from "@/lib/api";

type Step = "username" | "login" | "setup";

export default function LoginPage() {
  const { login, setupPassword, checkPasswordStatus, user, loading } = useAuth();
  const router = useRouter();
  const [step, setStep] = useState<Step>("username");
  const [username, setUsername] = useState("carol");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [inviteCode, setInviteCode] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!loading && user) router.replace("/");
  }, [loading, user, router]);

  async function onContinueUsername(e: FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      const needsSetup = await checkPasswordStatus(username);
      setPassword("");
      setConfirmPassword("");
      setInviteCode("");
      setStep(needsSetup ? "setup" : "login");
    } catch (err) {
      const apiErr = err as ApiError;
      setError(apiErr.message || "Não foi possível verificar o usuário");
    } finally {
      setSubmitting(false);
    }
  }

  async function onLogin(e: FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await login(username, password);
      router.replace("/");
    } catch (err) {
      const apiErr = err as ApiError;
      setError(apiErr.message || "Credenciais inválidas");
    } finally {
      setSubmitting(false);
    }
  }

  async function onSetup(e: FormEvent) {
    e.preventDefault();
    setError(null);
    if (password.length < 8) {
      setError("A senha deve ter pelo menos 8 caracteres");
      return;
    }
    if (password !== confirmPassword) {
      setError("As senhas não coincidem");
      return;
    }
    setSubmitting(true);
    try {
      await setupPassword(username, inviteCode, password);
      router.replace("/");
    } catch (err) {
      const apiErr = err as ApiError;
      setError(apiErr.message || "Não foi possível criar a senha");
    } finally {
      setSubmitting(false);
    }
  }

  function backToUsername() {
    setStep("username");
    setPassword("");
    setConfirmPassword("");
    setInviteCode("");
    setError(null);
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
          <p className="mt-4 text-base text-[var(--muted)]">
            {step === "setup" ? "Criar senha" : "Acesso da dona"}
          </p>
        </div>

        {step === "username" ? (
          <form
            onSubmit={onContinueUsername}
            className="space-y-4 rounded-2xl border border-[var(--line)] bg-[var(--panel)]/95 p-6 shadow-[0_24px_60px_-28px_rgba(51,51,51,0.28)]"
          >
            <Field label="Usuário">
              <input
                className={inputClass}
                type="text"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                required
                autoComplete="username"
                autoCapitalize="none"
                spellCheck={false}
              />
            </Field>
            {error ? <Alert tone="error">{error}</Alert> : null}
            <Button type="submit" className="w-full" disabled={submitting}>
              {submitting ? "Verificando…" : "Continuar"}
            </Button>
          </form>
        ) : null}

        {step === "login" ? (
          <form
            onSubmit={onLogin}
            className="space-y-4 rounded-2xl border border-[var(--line)] bg-[var(--panel)]/95 p-6 shadow-[0_24px_60px_-28px_rgba(51,51,51,0.28)]"
          >
            <Field label="Usuário">
              <input
                className={inputClass}
                type="text"
                value={username}
                readOnly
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
                autoFocus
              />
            </Field>
            {error ? <Alert tone="error">{error}</Alert> : null}
            <Button type="submit" className="w-full" disabled={submitting}>
              {submitting ? "Entrando…" : "Entrar"}
            </Button>
            <button
              type="button"
              onClick={backToUsername}
              className="w-full text-center text-sm text-[var(--muted)] underline-offset-2 hover:underline"
            >
              Trocar usuário
            </button>
          </form>
        ) : null}

        {step === "setup" ? (
          <form
            onSubmit={onSetup}
            className="space-y-4 rounded-2xl border border-[var(--line)] bg-[var(--panel)]/95 p-6 shadow-[0_24px_60px_-28px_rgba(51,51,51,0.28)]"
          >
            <p className="text-sm text-[var(--muted)]">
              Primeiro acesso: use o código que o Felipe te passou e escolha sua senha.
            </p>
            <Field label="Usuário">
              <input
                className={inputClass}
                type="text"
                value={username}
                readOnly
                autoComplete="username"
              />
            </Field>
            <Field label="Código de convite">
              <input
                className={inputClass}
                type="text"
                value={inviteCode}
                onChange={(e) => setInviteCode(e.target.value)}
                required
                autoComplete="one-time-code"
                autoFocus
              />
            </Field>
            <Field label="Nova senha">
              <input
                className={inputClass}
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                required
                minLength={8}
                autoComplete="new-password"
              />
            </Field>
            <Field label="Confirmar senha">
              <input
                className={inputClass}
                type="password"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                required
                minLength={8}
                autoComplete="new-password"
              />
            </Field>
            {error ? <Alert tone="error">{error}</Alert> : null}
            <Button type="submit" className="w-full" disabled={submitting}>
              {submitting ? "Salvando…" : "Criar senha e entrar"}
            </Button>
            <button
              type="button"
              onClick={backToUsername}
              className="w-full text-center text-sm text-[var(--muted)] underline-offset-2 hover:underline"
            >
              Trocar usuário
            </button>
          </form>
        ) : null}
      </div>
    </div>
  );
}
