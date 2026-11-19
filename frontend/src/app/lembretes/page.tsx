"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useSearchParams } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { ReminderItem } from "@/lib/types";
import { addDays, formatDateShort, formatTime, parseLocal, toInputDate } from "@/lib/format";
import {
  Alert,
  Button,
  EmptyState,
  PageHeader,
  SkeletonList,
  StatusPill,
  inputClass,
} from "@/components/ui";

export default function LembretesPage() {
  const search = useSearchParams();
  const [status, setStatus] = useState(search.get("status") || "falhou");
  const [from, setFrom] = useState(toInputDate(new Date()));
  const [to, setTo] = useState(toInputDate(addDays(new Date(), 7)));
  const [items, setItems] = useState<ReminderItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);

  async function load() {
    setLoading(true);
    setError(null);
    try {
      const q = new URLSearchParams({ status, from, to });
      setItems(await api<ReminderItem[]>(`/api/reminders?${q.toString()}`));
    } catch {
      setError("Falha ao consultar lembretes");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
  }, [status, from, to]); // eslint-disable-line react-hooks/exhaustive-deps

  async function resend(appointmentId: string) {
    setBusyId(appointmentId);
    setError(null);
    try {
      await api(`/api/reminders/${appointmentId}/resend`, { method: "POST" });
      await load();
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div className="animate-fade">
      <PageHeader title="Lembretes WhatsApp" subtitle="Fila operacional — foco em falhas" />
      <div className="mb-4 flex flex-wrap gap-3">
        <select className={inputClass + " w-auto"} value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="falhou">Falhou</option>
          <option value="pendente">Pendente</option>
          <option value="enviado">Enviado</option>
          <option value="cancelado">Cancelado</option>
          <option value="n/a">n/a</option>
        </select>
        <input className={inputClass + " w-auto"} type="date" value={from} onChange={(e) => setFrom(e.target.value)} />
        <input className={inputClass + " w-auto"} type="date" value={to} onChange={(e) => setTo(e.target.value)} />
      </div>

      {loading ? <SkeletonList /> : null}
      {error ? <Alert tone="error">{error}</Alert> : null}
      {!loading && !error && items.length === 0 ? (
        <EmptyState
          message={
            status === "falhou"
              ? "Nenhuma falha — tudo enviado"
              : "Nenhum lembrete neste filtro"
          }
        />
      ) : null}

      {!loading && items.length > 0 ? (
        <ul className="space-y-3">
          {items.map((item) => {
            const start = parseLocal(item.appointmentStartAt);
            return (
              <li
                key={item.appointmentId}
                className="rounded-lg border border-[var(--line)] bg-[var(--panel)]/70 px-4 py-3"
              >
                <div className="flex flex-wrap items-center gap-2">
                  <StatusPill status={item.reminderStatus} />
                  <span className="font-medium">
                    {item.clientName} · {item.procedureName} · {formatDateShort(start)}{" "}
                    {formatTime(start)}
                  </span>
                </div>
                <p className="mt-1 text-sm text-[var(--muted)]">
                  Envio previsto{" "}
                  {item.reminderScheduledFor
                    ? `${formatDateShort(parseLocal(item.reminderScheduledFor))} ${formatTime(parseLocal(item.reminderScheduledFor))}`
                    : "—"}
                  {item.reminderError ? ` · Erro: ${item.reminderError}` : ""}
                </p>
                <div className="mt-3 flex flex-wrap gap-2">
                  {(item.reminderStatus === "falhou" || item.reminderStatus === "pendente") && (
                    <Button
                      variant="secondary"
                      disabled={busyId === item.appointmentId}
                      onClick={() => resend(item.appointmentId)}
                    >
                      {busyId === item.appointmentId ? "Reenviando…" : "Reenviar"}
                    </Button>
                  )}
                  <Link
                    href={`/agenda/${item.appointmentId}`}
                    className="inline-flex items-center text-sm text-[var(--accent)] underline"
                  >
                    Abrir agendamento
                  </Link>
                </div>
              </li>
            );
          })}
        </ul>
      ) : null}
    </div>
  );
}
