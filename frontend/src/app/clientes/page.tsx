"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import type { Client } from "@/lib/types";
import { Alert, ButtonLink, EmptyState, PageHeader, SkeletonList, inputClass } from "@/components/ui";

export default function ClientesPage() {
  const [q, setQ] = useState("");
  const [items, setItems] = useState<Client[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  async function load(query = q) {
    setLoading(true);
    setError(null);
    try {
      const path = query.trim() ? `/api/clients?q=${encodeURIComponent(query.trim())}` : "/api/clients";
      setItems(await api<Client[]>(path));
    } catch {
      setError("Falha ao buscar clientes");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load("");
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  return (
    <div className="animate-fade">
      <PageHeader
        title="Clientes"
        actions={<ButtonLink href="/clientes/novo">+ Novo cliente</ButtonLink>}
      />
      <div className="mb-4">
        <input
          className={inputClass}
          placeholder="Buscar por nome ou WhatsApp…"
          value={q}
          onChange={(e) => setQ(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter") load(q);
          }}
        />
      </div>
      {loading ? <SkeletonList /> : null}
      {error ? <Alert tone="error">{error}</Alert> : null}
      {!loading && !error && items.length === 0 ? (
        <EmptyState
          message="Nenhum cliente"
          action={<ButtonLink href="/clientes/novo">Novo cliente</ButtonLink>}
        />
      ) : null}
      {!loading && items.length > 0 ? (
        <ul className="divide-y divide-[var(--line)] rounded-lg border border-[var(--line)] bg-[var(--panel)]/70">
          {items.map((c) => (
            <li key={c.id}>
              <Link
                href={`/clientes/${c.id}`}
                className="flex flex-wrap items-center justify-between gap-2 px-4 py-3 hover:bg-black/[0.02]"
              >
                <span className="font-medium">{c.name}</span>
                <span className="text-sm text-[var(--muted)]">{c.whatsapp}</span>
                <span className="w-full text-xs text-[var(--muted)]">
                  último: {c.lastAppointmentLabel || "—"}
                </span>
              </Link>
            </li>
          ))}
        </ul>
      ) : null}
    </div>
  );
}
