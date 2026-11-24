"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api, ApiError } from "@/lib/api";
import type { PackageFollowUp } from "@/lib/types";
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
} from "@/components/ui";

export default function PacotesPausadosPage() {
  const [minDays, setMinDays] = useState(45);
  const [data, setData] = useState<PackageFollowUp | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);

  async function load(days = minDays) {
    setLoading(true);
    setError(null);
    try {
      setData(await api<PackageFollowUp>(`/api/client-packages/follow-up?minDaysPaused=${days}`));
    } catch {
      setError("Falha ao carregar fila de pausados");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  async function resume(id: string) {
    setBusyId(id);
    setError(null);
    setInfo(null);
    try {
      await api(`/api/client-packages/${id}/resume`, { method: "POST" });
      setInfo("Pacote reativado");
      await load();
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
        title="Pacotes pausados"
        subtitle="Fila de retorno — clientes parados há tempo demais"
        actions={<ButtonLink href="/pacotes" variant="ghost">← Pacotes</ButtonLink>}
      />

      <div className={`${cardClass} mb-6 flex flex-wrap items-end gap-4`}>
        <Field label="Limite (dias pausado)" hint="Padrão 45 (≈ 1,5 mês). Carol pode ajustar 30–60.">
          <input
            className={inputClass + " w-32"}
            type="number"
            min={1}
            value={minDays}
            onChange={(e) => setMinDays(Number(e.target.value))}
          />
        </Field>
        <Button variant="secondary" onClick={() => load(minDays)}>
          Atualizar fila
        </Button>
      </div>

      {loading ? <SkeletonList /> : null}
      {error ? <Alert tone="error">{error}</Alert> : null}
      {info ? <Alert tone="ok">{info}</Alert> : null}

      {!loading && data && data.items.length === 0 ? (
        <EmptyState
          message={`Nenhum pacote pausado há ${data.thresholdDays} dias ou mais`}
        />
      ) : null}

      {!loading && data && data.items.length > 0 ? (
        <ul className="space-y-4">
          {data.items.map((item) => (
            <li key={item.id} className={cardClass}>
              <div className="flex flex-wrap items-center gap-3">
                <StatusPill status={item.status} />
                <span className="text-base font-semibold md:text-lg">
                  {item.clientName} · {item.packageName}
                </span>
              </div>
              <p className="mt-2 text-base text-[var(--muted)]">
                Pausado há {item.daysPaused ?? "—"} dias · WhatsApp {item.clientWhatsapp} · Sessões{" "}
                {item.sessionsUsed}/{item.sessionsTotal}
              </p>
              <div className="mt-4 flex flex-wrap gap-2.5">
                <Button
                  variant="secondary"
                  disabled={busyId === item.id}
                  onClick={() => remind(item.id)}
                >
                  {busyId === item.id ? "Enviando…" : "Lembrar no WhatsApp"}
                </Button>
                <Button disabled={busyId === item.id} onClick={() => resume(item.id)}>
                  Reativar
                </Button>
                <Link
                  href={`/clientes/${item.clientId}`}
                  className="inline-flex items-center text-base text-[var(--accent)] underline"
                >
                  Abrir cliente
                </Link>
              </div>
            </li>
          ))}
        </ul>
      ) : null}
    </div>
  );
}
