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
  listPanelClass,
  listRowClass,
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
        <ul className={listPanelClass}>
          {items.map((p) => (
            <li key={p.id}>
              <Link href={`/procedimentos/${p.id}/editar`} className={listRowClass}>
                <span className="min-w-[160px] flex-1 text-base font-semibold md:text-lg">
                  {p.name}
                </span>
                <span className="text-base text-[var(--muted)]">{p.durationMinutes} min</span>
                <span className="text-base text-[var(--muted)]">{formatMoney(p.basePrice)}</span>
                <span className="text-base text-[var(--muted)]">{p.category || "—"}</span>
                <StatusPill status={p.active ? "ativo" : "inativo"} />
              </Link>
            </li>
          ))}
        </ul>
      ) : null}
    </div>
  );
}
