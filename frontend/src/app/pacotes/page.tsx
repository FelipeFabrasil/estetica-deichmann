"use client";

import Link from "next/link";
import { useCallback, useEffect, useMemo, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { ClientPackage, PackageFollowUp, PackageStatus } from "@/lib/types";
import {
  Alert,
  Button,
  ButtonLink,
  EmptyState,
  Field,
  PageHeader,
  SkeletonList,
  StatusPill,
  cardClass,
  inputClass,
  listPanelClass,
} from "@/components/ui";

type Tab = "ativo" | "pausado" | "todos";

const TABS: { id: Tab; label: string }[] = [
  { id: "ativo", label: "Ativo" },
  { id: "pausado", label: "Pausado" },
  { id: "todos", label: "Todos" },
];

export default function PacotesPage() {
  const router = useRouter();
  const search = useSearchParams();
  const initialTab = (["ativo", "pausado", "todos"].includes(search.get("tab") || "")
    ? search.get("tab")
    : "ativo") as Tab;

  const [tab, setTab] = useState<Tab>(initialTab);
  const [items, setItems] = useState<ClientPackage[]>([]);
  const [followUp, setFollowUp] = useState<PackageFollowUp | null>(null);
  const [minDays, setMinDays] = useState(45);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);

  const selectTab = useCallback(
    (next: Tab) => {
      setTab(next);
      router.replace(`/pacotes?tab=${next}`, { scroll: false });
    },
    [router],
  );

  const load = useCallback(async (currentTab: Tab, days: number) => {
    setLoading(true);
    setError(null);
    try {
      const path =
        currentTab === "todos"
          ? "/api/client-packages"
          : `/api/client-packages?status=${currentTab}`;
      const list = await api<ClientPackage[]>(path);
      // Daily view: Ativo/Pausado focus; Todos includes concluídos but lists contracts by client.
      setItems(
        currentTab === "todos"
          ? list
          : list.filter((p) => p.status === currentTab),
      );
      if (currentTab === "pausado") {
        setFollowUp(await api<PackageFollowUp>(`/api/client-packages/follow-up?minDaysPaused=${days}`));
      } else {
        setFollowUp(null);
      }
    } catch {
      setError("Falha ao carregar pacotes das clientes");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load(tab, minDays);
  }, [tab, load]); // eslint-disable-line react-hooks/exhaustive-deps

  const followUpIds = useMemo(
    () => new Set((followUp?.items || []).map((i) => i.id)),
    [followUp],
  );

  const pausedWithoutFollowUp = useMemo(
    () => (tab === "pausado" ? items.filter((i) => !followUpIds.has(i.id)) : items),
    [tab, items, followUpIds],
  );

  async function pause(id: string) {
    setBusyId(id);
    setError(null);
    setInfo(null);
    try {
      await api(`/api/client-packages/${id}/pause`, { method: "POST" });
      setInfo("Pacote pausado");
      await load(tab, minDays);
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setBusyId(null);
    }
  }

  async function resume(id: string) {
    setBusyId(id);
    setError(null);
    setInfo(null);
    try {
      await api(`/api/client-packages/${id}/resume`, { method: "POST" });
      setInfo("Pacote reativado");
      await load(tab, minDays);
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setBusyId(null);
    }
  }

  async function remind(id: string) {
    setBusyId(id);
    setError(null);
    setInfo(null);
    try {
      const result = await api<{ success: boolean; stubbed: boolean; error?: string | null }>(
        `/api/client-packages/${id}/remind`,
        { method: "POST", body: JSON.stringify({}) },
      );
      if (!result.success) {
        setError(result.error || "Falha ao enviar lembrete");
      } else {
        setInfo(
          result.stubbed
            ? "Lembrete registrado (stub — Evolution não configurada)"
            : "Mensagem enviada via WhatsApp",
        );
      }
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div className="animate-fade">
      <PageHeader
        title="Pacotes"
        subtitle="Clientes com pacote contratado — visão do dia a dia"
        actions={
          <>
            <ButtonLink href="/pacotes/modelos" variant="secondary">
              Modelos
            </ButtonLink>
            <ButtonLink href="/clientes" variant="ghost">
              Vincular em cliente
            </ButtonLink>
          </>
        }
      />

      <div className="mb-6 flex flex-wrap gap-2">
        {TABS.map((t) => (
          <button
            key={t.id}
            type="button"
            onClick={() => selectTab(t.id)}
            className={`rounded-lg px-4 py-2 text-base transition ${
              tab === t.id
                ? "bg-[var(--accent-soft)] font-medium text-[var(--ink)]"
                : "text-[var(--muted)] hover:bg-black/[0.03]"
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {error ? <Alert tone="error">{error}</Alert> : null}
      {info ? <Alert tone="ok">{info}</Alert> : null}
      {loading ? <SkeletonList /> : null}

      {!loading && tab === "pausado" && followUp ? (
        <section className="mb-8">
          <div className="mb-3 flex flex-wrap items-end justify-between gap-3">
            <div>
              <h2 className="font-display text-xl text-[var(--ink)]">Retorno</h2>
              <p className="mt-1 text-sm text-[var(--muted)]">
                Pausados há {followUp.thresholdDays}+ dias — vale mandar mensagem
              </p>
            </div>
            <div className="flex flex-wrap items-end gap-2">
              <Field label="Dias">
                <input
                  className={inputClass + " w-24"}
                  type="number"
                  min={1}
                  value={minDays}
                  onChange={(e) => setMinDays(Number(e.target.value))}
                />
              </Field>
              <Button variant="secondary" onClick={() => load("pausado", minDays)}>
                Atualizar
              </Button>
            </div>
          </div>
          {followUp.items.length === 0 ? (
            <p className="rounded-xl border border-dashed border-[var(--line)] px-5 py-6 text-base text-[var(--muted)]">
              Nenhuma cliente na fila de retorno com este limite
            </p>
          ) : (
            <ul className="space-y-3">
              {followUp.items.map((item) => (
                <ContractRow
                  key={item.id}
                  item={item}
                  busyId={busyId}
                  onPause={pause}
                  onResume={resume}
                  onRemind={remind}
                  emphasize
                />
              ))}
            </ul>
          )}
        </section>
      ) : null}

      {!loading && !error ? (
        <>
          {tab === "pausado" ? (
            <h2 className="font-display text-xl text-[var(--ink)] mb-3">Todos os pausados</h2>
          ) : null}
          {(tab === "pausado" ? pausedWithoutFollowUp : items).length === 0 ? (
            <EmptyState
              message={
                tab === "ativo"
                  ? "Nenhuma cliente com pacote ativo"
                  : tab === "pausado"
                    ? followUp && followUp.items.length > 0
                      ? "Só há pausados na fila de retorno acima"
                      : "Nenhuma cliente com pacote pausado"
                    : "Nenhuma cliente com pacote contratado"
              }
              action={
                <ButtonLink href="/clientes" variant="secondary">
                  Ir aos clientes
                </ButtonLink>
              }
            />
          ) : (
            <ul className={`${listPanelClass} divide-y divide-[var(--line)]`}>
              {(tab === "pausado" ? pausedWithoutFollowUp : items).map((item) => (
                <li key={item.id} className="px-5 py-5 md:px-6 md:py-6">
                  <ContractRow
                    item={item}
                    busyId={busyId}
                    onPause={pause}
                    onResume={resume}
                    onRemind={remind}
                  />
                </li>
              ))}
            </ul>
          )}
        </>
      ) : null}
    </div>
  );
}

function ContractRow({
  item,
  busyId,
  onPause,
  onResume,
  onRemind,
  emphasize,
}: {
  item: ClientPackage;
  busyId: string | null;
  onPause: (id: string) => void;
  onResume: (id: string) => void;
  onRemind: (id: string) => void;
  emphasize?: boolean;
}) {
  const status = item.status as PackageStatus;
  return (
    <div className={emphasize ? cardClass : undefined}>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="min-w-0 flex flex-wrap items-center gap-3">
          <StatusPill status={status} />
          <div>
            <p className="text-base font-semibold md:text-lg text-[var(--ink)]">
              {item.clientName}
            </p>
            <p className="text-base text-[var(--muted)]">
              {item.packageName} · {item.sessionsUsed}/{item.sessionsTotal} sessões
              {status === "pausado" && item.daysPaused != null
                ? ` · pausado há ${item.daysPaused} dias`
                : null}
            </p>
          </div>
        </div>
        <div className="flex flex-wrap gap-2.5">
          {status === "ativo" ? (
            <Button
              variant="secondary"
              disabled={busyId === item.id}
              onClick={() => onPause(item.id)}
            >
              Pausar
            </Button>
          ) : null}
          {status === "pausado" ? (
            <>
              {emphasize ? (
                <Button
                  variant="secondary"
                  disabled={busyId === item.id}
                  onClick={() => onRemind(item.id)}
                >
                  {busyId === item.id ? "Enviando…" : "Lembrar"}
                </Button>
              ) : null}
              <Button disabled={busyId === item.id} onClick={() => onResume(item.id)}>
                Retomar
              </Button>
            </>
          ) : null}
          <Link
            href={`/clientes/${item.clientId}`}
            className="inline-flex items-center text-base text-[var(--accent)] underline"
          >
            Cliente
          </Link>
        </div>
      </div>
    </div>
  );
}
