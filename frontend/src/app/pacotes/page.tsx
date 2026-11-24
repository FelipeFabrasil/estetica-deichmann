"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import type { PackageTemplate } from "@/lib/types";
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

export default function PacotesPage() {
  const [filter, setFilter] = useState<"ativos" | "todos">("ativos");
  const [items, setItems] = useState<PackageTemplate[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  async function load(f = filter) {
    setLoading(true);
    setError(null);
    try {
      const path = f === "ativos" ? "/api/packages?active=true" : "/api/packages";
      setItems(await api<PackageTemplate[]>(path));
    } catch {
      setError("Falha ao carregar pacotes");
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
        title="Pacotes"
        subtitle="Modelos de tratamento com número de sessões"
        actions={
          <>
            <ButtonLink href="/pacotes/pausados" variant="secondary">
              Pausados
            </ButtonLink>
            <select
              className={inputClass + " w-auto"}
              value={filter}
              onChange={(e) => setFilter(e.target.value as "ativos" | "todos")}
            >
              <option value="ativos">Ativos</option>
              <option value="todos">Todos</option>
            </select>
            <ButtonLink href="/pacotes/novo">+ Novo</ButtonLink>
          </>
        }
      />
      {loading ? <SkeletonList /> : null}
      {error ? <Alert tone="error">{error}</Alert> : null}
      {!loading && !error && items.length === 0 ? (
        <EmptyState
          message="Cadastre o primeiro modelo de pacote"
          action={<ButtonLink href="/pacotes/novo">Novo pacote</ButtonLink>}
        />
      ) : null}
      {!loading && items.length > 0 ? (
        <ul className={listPanelClass}>
          {items.map((p) => (
            <li key={p.id}>
              <Link href={`/pacotes/${p.id}/editar`} className={listRowClass}>
                <span className="min-w-[160px] flex-1 text-base font-semibold md:text-lg">
                  {p.name}
                </span>
                <span className="text-base text-[var(--muted)]">{p.sessionCount} sessões</span>
                <span className="text-base text-[var(--muted)]">
                  {p.procedureName || "Sem procedimento"}
                </span>
                <StatusPill status={p.active ? "ativo" : "inativo"} />
              </Link>
            </li>
          ))}
        </ul>
      ) : null}
    </div>
  );
}
