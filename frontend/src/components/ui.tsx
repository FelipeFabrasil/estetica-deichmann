"use client";

import { useState } from "react";
import Link from "next/link";

export function PageHeader({
  title,
  actions,
  subtitle,
}: {
  title: string;
  subtitle?: string;
  actions?: React.ReactNode;
}) {
  return (
    <div className="mb-7 flex flex-wrap items-end justify-between gap-4">
      <div>
        <h1 className="font-display text-3xl md:text-4xl text-[var(--ink)]">{title}</h1>
        {subtitle ? <p className="mt-1.5 text-base text-[var(--muted)]">{subtitle}</p> : null}
      </div>
      {actions ? <div className="flex flex-wrap gap-2.5">{actions}</div> : null}
    </div>
  );
}

export function Button({
  children,
  variant = "primary",
  className = "",
  ...props
}: React.ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: "primary" | "secondary" | "ghost" | "danger";
}) {
  const styles = {
    primary: "bg-[var(--accent)] text-white hover:bg-[var(--accent-deep)]",
    secondary: "bg-white border border-[var(--line)] text-[var(--ink)] hover:bg-black/[0.02]",
    ghost: "bg-transparent text-[var(--muted)] hover:text-[var(--ink)]",
    danger: "bg-[var(--danger)] text-white hover:brightness-95",
  }[variant];
  return (
    <button
      className={`inline-flex items-center justify-center rounded-lg px-5 py-2.5 text-base font-medium transition disabled:opacity-50 ${styles} ${className}`}
      {...props}
    >
      {children}
    </button>
  );
}

export function ButtonLink({
  href,
  children,
  variant = "primary",
  className = "",
}: {
  href: string;
  children: React.ReactNode;
  variant?: "primary" | "secondary" | "ghost";
  className?: string;
}) {
  const styles = {
    primary: "bg-[var(--accent)] text-white hover:brightness-95",
    secondary: "bg-white border border-[var(--line)] text-[var(--ink)] hover:bg-black/[0.02]",
    ghost: "bg-transparent text-[var(--muted)] hover:text-[var(--ink)]",
  }[variant];
  return (
    <Link
      href={href}
      className={`inline-flex items-center justify-center rounded-lg px-5 py-2.5 text-base font-medium transition ${styles} ${className}`}
    >
      {children}
    </Link>
  );
}

export function Field({
  label,
  children,
  hint,
  error,
}: {
  label: string;
  children: React.ReactNode;
  hint?: string;
  error?: string;
}) {
  return (
    <label className="block space-y-2">
      <span className="text-base text-[var(--ink)]">{label}</span>
      {children}
      {hint ? <span className="block text-sm text-[var(--muted)]">{hint}</span> : null}
      {error ? <span className="block text-sm text-[var(--danger)]">{error}</span> : null}
    </label>
  );
}

export const inputClass =
  "w-full rounded-lg border border-[var(--line)] bg-white px-4 py-3 text-base text-[var(--ink)] outline-none focus:border-[var(--accent)] focus:ring-2 focus:ring-[var(--accent-soft)]";

export function PasswordInput({
  className = "",
  ...props
}: Omit<React.InputHTMLAttributes<HTMLInputElement>, "type">) {
  const [visible, setVisible] = useState(false);
  return (
    <span className="relative block">
      <input
        {...props}
        type={visible ? "text" : "password"}
        className={`${inputClass} pr-12 ${className}`.trim()}
      />
      <button
        type="button"
        onClick={(e) => {
          e.preventDefault();
          e.stopPropagation();
          setVisible((v) => !v);
        }}
        className="absolute inset-y-0 right-0 flex w-12 items-center justify-center text-[var(--muted)] hover:text-[var(--ink)]"
        aria-label={visible ? "Ocultar senha" : "Mostrar senha"}
        aria-pressed={visible}
      >
        {visible ? <EyeOffIcon /> : <EyeIcon />}
      </button>
    </span>
  );
}

function EyeIcon() {
  return (
    <svg width="22" height="22" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M2.4 12S6 5.5 12 5.5 21.6 12 21.6 12 18 18.5 12 18.5 2.4 12 2.4 12Z"
        stroke="currentColor"
        strokeWidth="1.7"
        strokeLinejoin="round"
      />
      <circle cx="12" cy="12" r="3.1" stroke="currentColor" strokeWidth="1.7" />
    </svg>
  );
}

function EyeOffIcon() {
  return (
    <svg width="22" height="22" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M3 3l18 18M10.1 10.2A3.1 3.1 0 0 0 12 15.1c.7 0 1.4-.24 1.9-.66M6.2 6.5C4.1 8 2.4 12 2.4 12S6 18.5 12 18.5c1.8 0 3.4-.5 4.8-1.3M9.5 5.8C10.3 5.6 11.1 5.5 12 5.5 18 5.5 21.6 12 21.6 12c-.4.7-1.1 1.8-2.1 2.9"
        stroke="currentColor"
        strokeWidth="1.7"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

/** Shared list shell for agenda / clientes / procedimentos */
export const listPanelClass =
  "divide-y divide-[var(--line)] rounded-xl border border-[var(--line)] bg-[var(--panel)]/70 overflow-hidden";

export const listRowClass =
  "flex flex-wrap items-center gap-3 px-5 py-5 md:px-6 md:py-6 hover:bg-black/[0.02] transition";

export const cardClass =
  "rounded-xl border border-[var(--line)] bg-[var(--panel)]/70 px-5 py-5 md:px-6 md:py-6";

export function StatusPill({ status }: { status: string }) {
  const label =
    status === "ativo"
      ? "Ativo"
      : status === "pausado"
        ? "Pausado"
        : status === "concluido"
          ? "Concluído"
          : status === "pendente"
            ? "Pendente"
            : status === "enviado"
              ? "Enviado"
              : status === "falhou"
                ? "Falhou"
                : status === "cancelado"
                  ? "Cancelado"
                  : status === "n/a"
                    ? "n/a"
                    : status;
  const tone =
    status === "falhou" || status === "cancelado" || status === "no-show" || status === "pausado"
      ? "bg-rose-100 text-rose-800"
      : status === "enviado" || status === "confirmado" || status === "concluido" || status === "ativo"
        ? "bg-emerald-100 text-emerald-800"
        : status === "pendente" || status === "agendado"
          ? "bg-amber-100 text-amber-900"
          : "bg-stone-100 text-stone-700";
  return (
    <span className={`inline-flex rounded-lg px-2.5 py-1 text-sm font-medium ${tone}`}>
      {label}
    </span>
  );
}

export function EmptyState({
  message,
  action,
}: {
  message: string;
  action?: React.ReactNode;
}) {
  return (
    <div className="rounded-xl border border-dashed border-[var(--line)] px-8 py-16 text-center">
      <p className="text-base text-[var(--muted)]">{message}</p>
      {action ? <div className="mt-5 flex justify-center">{action}</div> : null}
    </div>
  );
}

export function Alert({ children, tone = "warn" }: { children: React.ReactNode; tone?: "warn" | "error" | "ok" }) {
  const cls =
    tone === "error"
      ? "border-rose-200 bg-rose-50 text-rose-900"
      : tone === "ok"
        ? "border-emerald-200 bg-emerald-50 text-emerald-900"
        : "border-amber-200 bg-amber-50 text-amber-950";
  return <div className={`rounded-lg border px-5 py-4 text-base ${cls}`}>{children}</div>;
}

export function SkeletonList() {
  return (
    <div className="space-y-4 animate-pulse">
      {[1, 2, 3, 4].map((i) => (
        <div key={i} className="h-20 rounded-xl bg-black/[0.05]" />
      ))}
    </div>
  );
}
