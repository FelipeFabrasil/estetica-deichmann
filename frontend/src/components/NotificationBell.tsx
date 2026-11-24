"use client";

import Link from "next/link";
import { useCallback, useEffect, useRef, useState } from "react";
import { api } from "@/lib/api";
import type { PackageFollowUp } from "@/lib/types";

function BellIcon({ className }: { className?: string }) {
  return (
    <svg
      className={className}
      width="22"
      height="22"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.75"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden
    >
      <path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9" />
      <path d="M10.3 21a1.94 1.94 0 0 0 3.4 0" />
    </svg>
  );
}

export function NotificationBell() {
  const [open, setOpen] = useState(false);
  const [data, setData] = useState<PackageFollowUp | null>(null);
  const [loading, setLoading] = useState(true);
  const rootRef = useRef<HTMLDivElement>(null);

  const load = useCallback(async () => {
    try {
      const followUp = await api<PackageFollowUp>("/api/client-packages/follow-up");
      setData(followUp);
    } catch {
      setData({ thresholdDays: 45, count: 0, items: [] });
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  useEffect(() => {
    if (!open) return;
    load();
  }, [open, load]);

  useEffect(() => {
    function onPointerDown(e: MouseEvent) {
      if (!rootRef.current?.contains(e.target as Node)) {
        setOpen(false);
      }
    }
    function onKey(e: KeyboardEvent) {
      if (e.key === "Escape") setOpen(false);
    }
    document.addEventListener("mousedown", onPointerDown);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("mousedown", onPointerDown);
      document.removeEventListener("keydown", onKey);
    };
  }, []);

  const count = data?.count ?? 0;
  const badge = count > 9 ? "9+" : String(count);

  return (
    <div className="relative" ref={rootRef}>
      <button
        type="button"
        aria-label={
          count > 0
            ? `Notificações: ${count} pacote${count === 1 ? "" : "s"} pausado${count === 1 ? "" : "s"} para retorno`
            : "Notificações"
        }
        aria-expanded={open}
        aria-haspopup="dialog"
        onClick={() => setOpen((v) => !v)}
        className="relative inline-flex h-10 w-10 items-center justify-center rounded-full text-[var(--ink)] transition hover:bg-black/[0.04] focus:outline-none focus-visible:ring-2 focus-visible:ring-[var(--accent)]"
      >
        <BellIcon />
        {!loading && count > 0 ? (
          <span className="absolute right-1 top-1 flex h-[1.125rem] min-w-[1.125rem] items-center justify-center rounded-full bg-[var(--danger)] px-1 text-[10px] font-semibold leading-none text-white">
            {badge}
          </span>
        ) : null}
      </button>

      {open ? (
        <div
          role="dialog"
          aria-label="Avisos de pacotes pausados"
          className="absolute right-0 z-40 mt-2 w-[min(100vw-2rem,22rem)] overflow-hidden rounded-2xl border border-[var(--line)] bg-[var(--panel)] shadow-[0_18px_40px_-24px_rgba(51,51,51,0.45)]"
        >
          <div className="border-b border-[var(--line)] px-4 py-3">
            <p className="font-display text-lg text-[var(--ink)]">Avisos</p>
            <p className="mt-0.5 text-sm text-[var(--muted)]">
              Pacotes pausados há {data?.thresholdDays ?? 45}+ dias
            </p>
          </div>

          {loading ? (
            <p className="px-4 py-6 text-sm text-[var(--muted)]">Carregando…</p>
          ) : count === 0 ? (
            <p className="px-4 py-6 text-sm text-[var(--muted)]">
              Nenhum retorno pendente no momento
            </p>
          ) : (
            <ul className="max-h-80 overflow-y-auto divide-y divide-[var(--line)]">
              {(data?.items || []).map((item) => (
                <li key={item.id}>
                  <Link
                    href={`/clientes/${item.clientId}`}
                    onClick={() => setOpen(false)}
                    className="block px-4 py-3.5 transition hover:bg-[var(--accent-soft)]/50"
                  >
                    <p className="text-sm font-medium text-[var(--ink)]">
                      {item.clientName} está com o pacote pausado há{" "}
                      {item.daysPaused ?? "—"} dias
                    </p>
                    <p className="mt-1 text-sm text-[var(--muted)]">
                      {item.packageName} · {item.sessionsUsed}/{item.sessionsTotal} sessões
                    </p>
                  </Link>
                </li>
              ))}
            </ul>
          )}

          <div className="border-t border-[var(--line)] px-4 py-3">
            <Link
              href="/pacotes?tab=pausado"
              onClick={() => setOpen(false)}
              className="text-sm font-medium text-[var(--accent)] hover:underline"
            >
              Ver pacotes pausados →
            </Link>
          </div>
        </div>
      ) : null}
    </div>
  );
}
