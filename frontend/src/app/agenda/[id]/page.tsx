"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useParams, useSearchParams } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import { agendaHref, isAgendaPath, safeInternalPath, withRetorno } from "@/lib/agenda-return";
import type { Appointment } from "@/lib/types";
import { formatDateShort, formatTime, parseLocal, statusLabel } from "@/lib/format";
import {
  Alert,
  Button,
  ButtonLink,
  PageHeader,
  SkeletonList,
  StatusPill,
} from "@/components/ui";

export default function AppointmentDetailPage() {
  const { id } = useParams<{ id: string }>();
  const search = useSearchParams();
  const retorno = search.get("retorno");
  const [item, setItem] = useState<Appointment | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

  async function load() {
    try {
      setItem(await api<Appointment>(`/api/appointments/${id}`));
    } catch {
      setError("Não foi possível carregar o agendamento");
    }
  }

  useEffect(() => {
    load();
  }, [id]); // eslint-disable-line react-hooks/exhaustive-deps

  async function act(path: string, body?: unknown) {
    setBusy(true);
    setNotice(null);
    try {
      const updated = await api<Appointment>(`/api/appointments/${id}${path}`, {
        method: "POST",
        body: body ? JSON.stringify(body) : undefined,
      });
      setItem(updated);
      if (path === "/cancel" || path.includes("confirm")) {
        setNotice("Lembrete WhatsApp atualizado");
      }
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setBusy(false);
    }
  }

  if (!item && !error) return <SkeletonList />;
  if (error && !item) return <Alert tone="error">{error}</Alert>;
  if (!item) return null;

  const start = parseLocal(item.startAt);
  const end = parseLocal(item.endAt);
  const canConfirm = item.status === "agendado";
  const canComplete = item.status === "agendado" || item.status === "confirmado";
  const canCancel = item.status !== "concluido" && item.status !== "cancelado";
  const safeRetorno = safeInternalPath(retorno);
  const agendaBack =
    safeRetorno && isAgendaPath(safeRetorno) ? safeRetorno : agendaHref("dia", start);

  return (
    <div className="animate-rise max-w-2xl">
      <PageHeader
        title={`${item.clientName} · ${item.procedureName}`}
        subtitle={`${formatDateShort(start)} · ${formatTime(start)}–${formatTime(end)} · ${item.professionalName}`}
        actions={<ButtonLink href={agendaBack} variant="ghost">← Agenda</ButtonLink>}
      />

      <div className="space-y-5 rounded-xl border border-[var(--line)] bg-[var(--panel)]/80 p-6 md:p-8">
        <div className="flex flex-wrap items-center gap-3">
          <span className="text-base text-[var(--muted)]">Status:</span>
          <StatusPill status={statusLabel(item.status)} />
          <span className="text-base text-[var(--muted)]">Lembrete WA:</span>
          <StatusPill status={item.reminderStatus} />
          {item.reminderSentAt ? (
            <span className="text-sm text-[var(--muted)]">
              {formatDateShort(new Date(item.reminderSentAt))}
            </span>
          ) : null}
        </div>

        {item.observations ? (
          <p className="text-base">
            <span className="text-[var(--muted)]">Obs.: </span>
            {item.observations}
          </p>
        ) : null}

        {item.reminderStatus === "falhou" ? (
          <Alert tone="error">
            Falha no WhatsApp: {item.reminderError || "erro desconhecido"}.{" "}
            <Link href="/lembretes?status=falhou" className="underline">
              Ver lembretes / Reenviar
            </Link>
          </Alert>
        ) : null}

        {notice ? <Alert tone="ok">{notice}</Alert> : null}
        {error ? <Alert tone="error">{error}</Alert> : null}

        <div className="flex flex-wrap gap-2.5 pt-2">
          {canConfirm ? (
            <Button disabled={busy} onClick={() => act("/confirm")}>
              Confirmar
            </Button>
          ) : null}
          {canComplete ? (
            <ButtonLink href={withRetorno(`/agenda/${id}/atendimento`, retorno)}>
              Concluir atendimento
            </ButtonLink>
          ) : null}
          <ButtonLink href={withRetorno(`/agenda/${id}/editar`, retorno)} variant="secondary">
            Remarcar
          </ButtonLink>
          {canCancel ? (
            <Button
              variant="secondary"
              disabled={busy}
              onClick={async () => {
                const reason = window.prompt("Motivo do cancelamento (opcional)") || "";
                await act("/cancel", { reason });
                setNotice("Lembrete WhatsApp atualizado");
              }}
            >
              Cancelar
            </Button>
          ) : null}
          {canComplete ? (
            <Button variant="ghost" disabled={busy} onClick={() => act("/no-show")}>
              No-show
            </Button>
          ) : null}
        </div>

        {item.status === "concluido" ? (
          <div className="space-y-1.5 border-t border-[var(--line)] pt-5 text-base">
            <p>
              <span className="text-[var(--muted)]">Anotações: </span>
              {item.treatmentNotes || "—"}
            </p>
            <p>
              <span className="text-[var(--muted)]">Próxima recomendação: </span>
              {item.nextRecommendation || "—"}
            </p>
          </div>
        ) : null}
      </div>
    </div>
  );
}
