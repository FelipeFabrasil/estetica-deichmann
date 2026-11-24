"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import type { Professional } from "@/lib/types";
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

export default function ProfissionaisPage() {
  const [filter, setFilter] = useState<"ativos" | "todos">("ativos");
  const [items, setItems] = useState<Professional[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  async function load(f = filter) {
    setLoading(true);
    setError(null);
    try {
      const path = f === "ativos" ? "/api/professionals?active=true" : "/api/professionals";
      setItems(await api<Professional[]>(path));
    } catch {
      setError("Falha ao carregar profissionais");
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
        title="Profissionais"
        subtitle="Equipe da agenda — sem login próprio"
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
            <ButtonLink href="/profissional/novo">+ Novo</ButtonLink>
          </>
        }
      />
      {loading ? <SkeletonList /> : null}
      {error ? <Alert tone="error">{error}</Alert> : null}
      {!loading && !error && items.length === 0 ? (
        <EmptyState
          message="Cadastre o primeiro profissional"
          action={<ButtonLink href="/profissional/novo">Novo profissional</ButtonLink>}
        />
      ) : null}
      {!loading && items.length > 0 ? (
        <ul className={listPanelClass}>
          {items.map((p) => {
            const activeDays = p.workHours.filter((h) => h.active).length;
            return (
              <li key={p.id}>
                <Link href={`/profissional/${p.id}/editar`} className={listRowClass}>
                  <span className="min-w-[160px] flex-1 text-base font-semibold md:text-lg">
                    {p.name}
                  </span>
                  <span className="text-base text-[var(--muted)]">
                    {activeDays} dia{activeDays === 1 ? "" : "s"}/semana
                  </span>
                  <StatusPill status={p.active ? "ativo" : "inativo"} />
                </Link>
              </li>
            );
          })}
        </ul>
      ) : null}
    </div>
  );
}
