"use client";

import Link from "next/link";
import { useEffect, useMemo, useState } from "react";
import { useSearchParams, useRouter } from "next/navigation";
import { useAuth } from "@/components/AuthProvider";
import { api } from "@/lib/api";
import type { AgendaResponse } from "@/lib/types";
import {
  addDays,
  formatDayHeading,
  formatTime,
  parseLocal,
  startOfWeek,
  toInputDate,
} from "@/lib/format";
import {
  Alert,
  Button,
  ButtonLink,
  EmptyState,
  PageHeader,
  SkeletonList,
  StatusPill,
  listPanelClass,
  listRowClass,
} from "@/components/ui";

function firstName(fullName?: string | null): string {
  if (!fullName?.trim()) return "Carol";
  return fullName.trim().split(/\s+/)[0];
}

export default function AgendaPage() {
  const { user } = useAuth();
  const search = useSearchParams();
  const router = useRouter();
  const vista = search.get("vista") === "semana" ? "semana" : "dia";
  const dateParam = search.get("data");
  const current = dateParam ? parseLocal(`${dateParam}T12:00:00`) : new Date();
  const welcomeName = firstName(user?.name);

  const [data, setData] = useState<AgendaResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const range = useMemo(() => {
    if (vista === "semana") {
      const start = startOfWeek(current);
      return { from: toInputDate(start), to: toInputDate(addDays(start, 6)), start };
    }
    return { from: toInputDate(current), to: toInputDate(current), start: current };
  }, [vista, dateParam]); // eslint-disable-line react-hooks/exhaustive-deps

  function setDate(d: Date, nextVista = vista) {
    const q = new URLSearchParams();
    q.set("data", toInputDate(d));
    if (nextVista === "semana") q.set("vista", "semana");
    router.push(`/agenda?${q.toString()}`);
  }

  async function load() {
    setLoading(true);
    setError(null);
    try {
      const res = await api<AgendaResponse>(
        `/api/appointments/agenda?from=${range.from}&to=${range.to}`,
      );
      setData(res);
    } catch {
      setError("Não foi possível carregar a agenda");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
  }, [range.from, range.to]); // eslint-disable-line react-hooks/exhaustive-deps

  return (
    <div className="animate-fade">
      <p className="font-display mb-2 text-2xl text-[var(--ink)] md:text-3xl">
        Bem-vinda, {welcomeName}
      </p>
      <PageHeader
        title="Agenda"
        subtitle={
          vista === "semana"
            ? `Semana ${formatDayHeading(range.start).replace(/^[^,]+, /, "")} – ${formatDayHeading(addDays(range.start, 6)).replace(/^[^,]+, /, "")}`
            : formatDayHeading(current)
        }
        actions={
          <>
            <Button
              variant="secondary"
              onClick={() =>
                setDate(addDays(vista === "semana" ? range.start : current, vista === "semana" ? -7 : -1))
              }
            >
              ◀
            </Button>
            <Button variant="secondary" onClick={() => setDate(new Date())}>
              Hoje
            </Button>
            <Button
              variant="secondary"
              onClick={() =>
                setDate(addDays(vista === "semana" ? range.start : current, vista === "semana" ? 7 : 1))
              }
            >
              ▶
            </Button>
            <Button
              variant={vista === "dia" ? "primary" : "secondary"}
              onClick={() => setDate(current, "dia")}
            >
              Dia
            </Button>
            <Button
              variant={vista === "semana" ? "primary" : "secondary"}
              onClick={() => setDate(current, "semana")}
            >
              Semana
            </Button>
            <ButtonLink href="/agenda/novo">+ Novo</ButtonLink>
          </>
        }
      />

      {data && data.failedRemindersCount > 0 ? (
        <div className="mb-4">
          <Alert tone="error">
            {data.failedRemindersCount} lembrete(s) WhatsApp falhou.{" "}
            <Link href="/lembretes?status=falhou" className="underline">
              Ver lembretes
            </Link>
          </Alert>
        </div>
      ) : null}

      {loading ? <SkeletonList /> : null}
      {error ? (
        <Alert tone="error">
          {error}{" "}
          <button type="button" className="underline" onClick={load}>
            Tentar de novo
          </button>
        </Alert>
      ) : null}

      {!loading && !error && data && vista === "dia" ? (
        <DayView data={data} day={current} />
      ) : null}
      {!loading && !error && data && vista === "semana" ? (
        <WeekView data={data} start={range.start} />
      ) : null}
    </div>
  );
}

function DayView({ data, day }: { data: AgendaResponse; day: Date }) {
  const items = [
    ...data.appointments.map((a) => ({
      kind: "appt" as const,
      start: parseLocal(a.startAt),
      end: parseLocal(a.endAt),
      a,
    })),
    ...data.blocks.map((b) => ({
      kind: "block" as const,
      start: parseLocal(b.startAt),
      end: parseLocal(b.endAt),
      b,
    })),
  ].sort((x, y) => x.start.getTime() - y.start.getTime());

  if (items.length === 0) {
    return (
      <EmptyState
        message="Nenhum horário neste dia"
        action={<ButtonLink href={`/agenda/novo?data=${toInputDate(day)}`}>Novo agendamento</ButtonLink>}
      />
    );
  }

  return (
    <ul className={listPanelClass}>
      {items.map((item) =>
        item.kind === "block" ? (
          <li
            key={`b-${item.b.id}`}
            className="flex gap-4 bg-[var(--blush)]/35 px-5 py-5 text-base text-[var(--muted)] md:px-6 md:py-6"
          >
            <span className="w-16 shrink-0 text-lg font-semibold text-[var(--ink)]">
              {formatTime(item.start)}
            </span>
            <span className="text-base">— bloqueio: {item.b.reason} —</span>
          </li>
        ) : (
          <li key={item.a.id}>
            <Link href={`/agenda/${item.a.id}`} className={listRowClass}>
              <span className="w-16 shrink-0 text-lg font-semibold tabular-nums">
                {formatTime(item.start)}
              </span>
              <span className="min-w-[180px] flex-1 text-base md:text-lg">
                {item.a.clientName} · {item.a.procedureName}
              </span>
              <StatusPill status={item.a.status} />
              <span className="text-sm text-[var(--muted)]">
                WA: {item.a.reminderStatus}
              </span>
            </Link>
          </li>
        ),
      )}
    </ul>
  );
}

function WeekView({ data, start }: { data: AgendaResponse; start: Date }) {
  const days = Array.from({ length: 7 }, (_, i) => addDays(start, i));
  return (
    <div className="-mx-1 overflow-x-auto px-1">
      {/*
        Avoid 7 cramped columns at tablet (~768px): 2 → 4 → 7 by breakpoint.
        min-w on xl keeps cells readable; scroll if the viewport is still tight.
      */}
      <div className="grid min-w-0 grid-cols-2 gap-3 sm:grid-cols-3 md:grid-cols-4 xl:min-w-[980px] xl:grid-cols-7">
        {days.map((day) => {
          const key = toInputDate(day);
          const appts = data.appointments.filter(
            (a) => toInputDate(parseLocal(a.startAt)) === key,
          );
          const blocks = data.blocks.filter((b) => toInputDate(parseLocal(b.startAt)) === key);
          return (
            <div
              key={key}
              className="min-h-48 min-w-0 rounded-xl border border-[var(--line)] bg-[var(--panel)]/70 p-3"
            >
              <div className="mb-3 flex items-center justify-between gap-1">
                <p className="truncate text-sm font-medium uppercase tracking-wide text-[var(--muted)]">
                  {formatDayHeading(day).split(",")[0]} {day.getDate()}
                </p>
                <Link
                  href={`/agenda/novo?data=${key}`}
                  className="shrink-0 text-base font-medium text-[var(--accent)]"
                >
                  +
                </Link>
              </div>
              <div className="space-y-2">
                {blocks.map((b) => (
                  <div
                    key={b.id}
                    className="truncate rounded-lg bg-[var(--blush)]/50 px-2.5 py-2 text-sm text-[var(--muted)]"
                  >
                    {formatTime(parseLocal(b.startAt))} {b.reason}
                  </div>
                ))}
                {appts.map((a) => (
                  <Link
                    key={a.id}
                    href={`/agenda/${a.id}`}
                    className="block truncate rounded-lg bg-[var(--accent-soft)] px-2.5 py-2 text-sm font-medium hover:brightness-95"
                  >
                    {formatTime(parseLocal(a.startAt))} {a.clientName.split(" ")[0]}
                  </Link>
                ))}
                {appts.length === 0 && blocks.length === 0 ? (
                  <p className="text-sm text-[var(--muted)]">—</p>
                ) : null}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
