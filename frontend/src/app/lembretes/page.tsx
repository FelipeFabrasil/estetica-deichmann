"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useSearchParams } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { BirthdaySend, MessageTemplate, ReminderItem } from "@/lib/types";
import { addDays, formatDateShort, formatTime, parseLocal, toInputDate } from "@/lib/format";
import {
  Alert,
  Button,
  EmptyState,
  Field,
  PageHeader,
  SkeletonList,
  StatusPill,
  cardClass,
  inputClass,
} from "@/components/ui";

type Tab = "agendamentos" | "aniversarios";

export default function LembretesPage() {
  const search = useSearchParams();
  const initialTab = (search.get("tab") === "aniversarios" ? "aniversarios" : "agendamentos") as Tab;
  const [tab, setTab] = useState<Tab>(initialTab);

  return (
    <div className="animate-fade">
      <PageHeader
        title="Lembretes WhatsApp"
        subtitle="Agendamentos 24h e aniversários — fila operacional"
      />
      <div className="mb-6 flex flex-wrap gap-2">
        <button
          type="button"
          onClick={() => setTab("agendamentos")}
          className={`rounded-lg px-4 py-2 text-base transition ${
            tab === "agendamentos"
              ? "bg-[var(--accent-soft)] font-medium text-[var(--ink)]"
              : "text-[var(--muted)] hover:bg-black/[0.03]"
          }`}
        >
          Agendamentos 24h
        </button>
        <button
          type="button"
          onClick={() => setTab("aniversarios")}
          className={`rounded-lg px-4 py-2 text-base transition ${
            tab === "aniversarios"
              ? "bg-[var(--accent-soft)] font-medium text-[var(--ink)]"
              : "text-[var(--muted)] hover:bg-black/[0.03]"
          }`}
        >
          Aniversários
        </button>
      </div>
      {tab === "agendamentos" ? <AppointmentReminders /> : <BirthdayReminders />}
    </div>
  );
}

function AppointmentReminders() {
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
    <>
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
            status === "falhou" ? "Nenhuma falha — tudo enviado" : "Nenhum lembrete neste filtro"
          }
        />
      ) : null}

      {!loading && items.length > 0 ? (
        <ul className="space-y-4">
          {items.map((item) => {
            const start = parseLocal(item.appointmentStartAt);
            return (
              <li key={item.appointmentId} className={cardClass}>
                <div className="flex flex-wrap items-center gap-3">
                  <StatusPill status={item.reminderStatus} />
                  <span className="text-base font-semibold md:text-lg">
                    {item.clientName} · {item.procedureName} · {formatDateShort(start)}{" "}
                    {formatTime(start)}
                  </span>
                </div>
                <p className="mt-2 text-base text-[var(--muted)]">
                  Envio previsto{" "}
                  {item.reminderScheduledFor
                    ? `${formatDateShort(parseLocal(item.reminderScheduledFor))} ${formatTime(parseLocal(item.reminderScheduledFor))}`
                    : "—"}
                  {item.reminderError ? ` · Erro: ${item.reminderError}` : ""}
                </p>
                <div className="mt-4 flex flex-wrap gap-2.5">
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
                    className="inline-flex items-center text-base text-[var(--accent)] underline"
                  >
                    Abrir agendamento
                  </Link>
                </div>
              </li>
            );
          })}
        </ul>
      ) : null}
    </>
  );
}

function BirthdayReminders() {
  const year = new Date().getFullYear();
  const [status, setStatus] = useState("todos");
  const [items, setItems] = useState<BirthdaySend[]>([]);
  const [template, setTemplate] = useState<MessageTemplate | null>(null);
  const [templateDraft, setTemplateDraft] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [savingTemplate, setSavingTemplate] = useState(false);
  const [running, setRunning] = useState(false);

  async function load() {
    setLoading(true);
    setError(null);
    try {
      const q = new URLSearchParams({ year: String(year), status });
      const [list, tmpl] = await Promise.all([
        api<BirthdaySend[]>(`/api/birthdays?${q.toString()}`),
        api<MessageTemplate>("/api/birthdays/template"),
      ]);
      setItems(list);
      setTemplate(tmpl);
      setTemplateDraft(tmpl.body);
    } catch {
      setError("Falha ao consultar aniversários");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
  }, [status]); // eslint-disable-line react-hooks/exhaustive-deps

  async function saveTemplate() {
    setSavingTemplate(true);
    setError(null);
    setInfo(null);
    try {
      const updated = await api<MessageTemplate>("/api/birthdays/template", {
        method: "PUT",
        body: JSON.stringify({ body: templateDraft }),
      });
      setTemplate(updated);
      setTemplateDraft(updated.body);
      setInfo("Template de aniversário atualizado");
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setSavingTemplate(false);
    }
  }

  async function runNow() {
    setRunning(true);
    setError(null);
    setInfo(null);
    try {
      const result = await api<{ processed: number }>("/api/birthdays/run", { method: "POST" });
      setInfo(
        result.processed === 0
          ? "Nenhum aniversário pendente para hoje (stub ok)"
          : `${result.processed} mensagem(ns) processada(s)`,
      );
      await load();
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setRunning(false);
    }
  }

  async function resend(id: string) {
    setBusyId(id);
    setError(null);
    try {
      await api(`/api/birthdays/${id}/resend`, { method: "POST" });
      await load();
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setBusyId(null);
    }
  }

  return (
    <>
      <div className={`${cardClass} mb-6 space-y-4`}>
        <div>
          <h2 className="font-display text-xl text-[var(--ink)]">Template do dia</h2>
          <p className="mt-1 text-sm text-[var(--muted)]">
            Use {"{nome}"} para o primeiro nome da cliente. Job diário às 09:00 (America/Sao_Paulo).
          </p>
        </div>
        <Field label="Mensagem">
          <textarea
            className={inputClass + " min-h-[110px]"}
            value={templateDraft}
            onChange={(e) => setTemplateDraft(e.target.value)}
          />
        </Field>
        <div className="flex flex-wrap gap-2.5">
          <Button disabled={savingTemplate || !templateDraft.trim()} onClick={saveTemplate}>
            {savingTemplate ? "Salvando…" : "Salvar template"}
          </Button>
          <Button variant="secondary" disabled={running} onClick={runNow}>
            {running ? "Processando…" : "Rodar agora (hoje)"}
          </Button>
        </div>
        {template?.updatedAt ? (
          <p className="text-sm text-[var(--muted)]">Atualizado em {template.updatedAt}</p>
        ) : null}
      </div>

      <div className="mb-4 flex flex-wrap gap-3">
        <select className={inputClass + " w-auto"} value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="todos">Todos {year}</option>
          <option value="enviado">Enviado</option>
          <option value="falhou">Falhou</option>
          <option value="pendente">Pendente</option>
        </select>
      </div>

      {loading ? <SkeletonList /> : null}
      {error ? <Alert tone="error">{error}</Alert> : null}
      {info ? <Alert tone="ok">{info}</Alert> : null}
      {!loading && !error && items.length === 0 ? (
        <EmptyState message="Nenhum envio de aniversário neste filtro" />
      ) : null}

      {!loading && items.length > 0 ? (
        <ul className="space-y-4">
          {items.map((item) => (
            <li key={item.id} className={cardClass}>
              <div className="flex flex-wrap items-center gap-3">
                <StatusPill status={item.status} />
                <span className="text-base font-semibold md:text-lg">
                  {item.clientName} · {item.clientWhatsapp}
                </span>
              </div>
              <p className="mt-2 text-base text-[var(--muted)]">{item.messageBody}</p>
              {item.error ? (
                <p className="mt-1 text-sm text-[var(--muted)]">Nota: {item.error}</p>
              ) : null}
              <div className="mt-4 flex flex-wrap gap-2.5">
                {(item.status === "falhou" || item.status === "pendente") && (
                  <Button
                    variant="secondary"
                    disabled={busyId === item.id}
                    onClick={() => resend(item.id)}
                  >
                    {busyId === item.id ? "Reenviando…" : "Reenviar"}
                  </Button>
                )}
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
    </>
  );
}
