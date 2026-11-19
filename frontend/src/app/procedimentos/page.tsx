"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import type { Procedure } from "@/lib/types";
import { formatMoney } from "@/lib/format";
import {
  Alert,
  ButtonLink,
  EmptyState,
  PageHeader,
  SkeletonList,
  StatusPill,
  inputClass,
} from "@/components/ui";

export default function ProcedimentosPage() {
  const [filter, setFilter] = useState<"ativos" | "todos">("ativos");
  const [items, setItems] = useState<Procedure[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  async function load(f = filter) {
    setLoading(true);
    setError(null);
    try {
      const path = f === "ativos" ? "/api/procedures?active=true" : "/api/procedures";
      setItems(await api<Procedure[]>(path));
    } catch {
      setError("Falha ao carregar procedimentos");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
  }, [filter]); // eslint-disable-line react-hooks/exhaustive-deps

  return (
    <div className="animate-fade">
      <PageHeader
        title="Procedimentos"
        actions={
          <>
            <select
              className={inputClass + " w-auto"}
              value={filter}
              onChange={(e) => setFilter(e.target.value as "ativos" | "todos")}
            >
              <option value="ativos">Ativos</option>
              <option value="todos">Todos</option>
            </select>
            <ButtonLink href="/procedimentos/novo">+ Novo</ButtonLink>
          </>
        }
      />
      {loading ? <SkeletonList /> : null}
      {error ? <Alert tone="error">{error}</Alert> : null}
      {!loading && !error && items.length === 0 ? (
        <EmptyState
          message="Cadastre o primeiro procedimento"
          action={<ButtonLink href="/procedimentos/novo">Novo procedimento</ButtonLink>}
        />
      ) : null}
      {!loading && items.length > 0 ? (
        <ul className="divide-y divide-[var(--line)] rounded-lg border border-[var(--line)] bg-[var(--panel)]/70">
          {items.map((p) => (
            <li key={p.id}>
              <Link
                href={`/procedimentos/${p.id}/editar`}
                className="flex flex-wrap items-center gap-3 px-4 py-3 hover:bg-black/[0.02]"
              >
                <span className="flex-1 font-medium min-w-[160px]">{p.name}</span>
                <span className="text-sm text-[var(--muted)]">{p.durationMinutes} min</span>
                <span className="text-sm text-[var(--muted)]">{formatMoney(p.basePrice)}</span>
                <span className="text-sm text-[var(--muted)]">{p.category || "—"}</span>
                <StatusPill status={p.active ? "ativo" : "inativo"} />
              </Link>
            </li>
          ))}
        </ul>
      ) : null}
    </div>
  );
}
