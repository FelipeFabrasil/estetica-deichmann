"use client";

import Link from "next/link";
import { useEffect, useMemo, useState } from "react";
import { useSearchParams, useRouter } from "next/navigation";
import { api } from "@/lib/api";
import { agendaHref, appointmentHref, type AgendaVista } from "@/lib/agenda-return";
import type { AgendaResponse, AppointmentStatus } from "@/lib/types";
import {
  addDays,
  addMonths,
  formatMonthYearUpper,
  formatTime,
  isSameDay,
  isSameMonth,
  monthGrid,
  overlapsDay,
  parseLocal,
  startOfWeek,
  toInputDate,
  weekdayShort,
} from "@/lib/format";
import {
  Alert,
  Button,
  ButtonLink,
  EmptyState,
  SkeletonList,
} from "@/components/ui";

export default function AgendaPage() {
  const search = useSearchParams();
  const router = useRouter();
  const vistaParam = search.get("vista");
  const vista: AgendaVista =
    vistaParam === "semana" ? "semana" : vistaParam === "mes" ? "mes" : "dia";
  const dateParam = search.get("data");
  const current = dateParam ? parseLocal(`${dateParam}T12:00:00`) : new Date();
  const today = useMemo(() => new Date(), []);
  const agendaReturn = agendaHref(vista, current);

  const [data, setData] = useState<AgendaResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const weekStart = useMemo(() => startOfWeek(current), [dateParam]); // eslint-disable-line react-hooks/exhaustive-deps
  const weekDays = useMemo(
    () => Array.from({ length: 7 }, (_, i) => addDays(weekStart, i)),
    [weekStart],
  );
  const monthCells = useMemo(() => monthGrid(current), [dateParam]); // eslint-disable-line react-hooks/exhaustive-deps
  const rangeFrom = vista === "mes" ? monthCells[0] : weekStart;
  const rangeTo = vista === "mes" ? monthCells[monthCells.length - 1] : addDays(weekStart, 6);

  function setDate(d: Date, nextVista = vista) {
    const q = new URLSearchParams();
    q.set("data", toInputDate(d));
    if (nextVista === "semana") q.set("vista", "semana");
    if (nextVista === "mes") q.set("vista", "mes");
    router.push(`/agenda?${q.toString()}`);
  }

  async function load() {
    setLoading(true);
    setError(null);
    try {
      const from = toInputDate(rangeFrom);
      const to = toInputDate(rangeTo);
      const res = await api<AgendaResponse>(
        `/api/appointments/agenda?from=${from}&to=${to}`,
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
  }, [rangeFrom.getTime(), rangeTo.getTime()]); // eslint-disable-line react-hooks/exhaustive-deps

  const dayLabel =
    vista === "mes"
      ? formatMonthYearUpper(current).split(" ")[0]
      : isSameDay(current, today)
        ? "HOJE"
        : weekdayShort(current);

  const countsByDay = useMemo(() => {
    const map: Record<string, number> = {};
    if (!data) return map;
    for (const day of weekDays) {
      const key = toInputDate(day);
      let n = 0;
      for (const a of data.appointments) {
        if (overlapsDay(parseLocal(a.startAt), parseLocal(a.endAt), day)) n++;
      }
      for (const b of data.blocks) {
        if (overlapsDay(parseLocal(b.startAt), parseLocal(b.endAt), day)) n++;
      }
      if (n > 0) map[key] = n;
    }
    return map;
  }, [data, weekDays]);

  return (
    <div className="agenda-surface animate-fade pb-32">
      <header className="mb-6 flex flex-wrap items-start justify-between gap-4">
        <div>
          <p className="text-xs font-medium tracking-[0.18em] text-[var(--muted)]">
            {formatMonthYearUpper(current)}
          </p>
          <h1 className="mt-1 font-display text-4xl text-[var(--ink)] md:text-5xl">
            {dayLabel}
          </h1>
          <p className="mt-1 text-base text-[var(--muted)]">Estética Deichmann · agenda</p>
        </div>
        <div className="flex w-full flex-wrap items-center gap-2 sm:w-auto">
          <Button
            variant="secondary"
            className="!px-3"
            onClick={() =>
              setDate(vista === "mes" ? addMonths(current, -1) : addDays(weekStart, -7))
            }
            aria-label={vista === "mes" ? "Mês anterior" : "Semana anterior"}
          >
            ◀
          </Button>
          <Button variant="secondary" onClick={() => setDate(new Date())}>
            Hoje
          </Button>
          <Button
            variant="secondary"
            className="!px-3"
            onClick={() =>
              setDate(vista === "mes" ? addMonths(current, 1) : addDays(weekStart, 7))
            }
            aria-label={vista === "mes" ? "Próximo mês" : "Próxima semana"}
          >
            ▶
          </Button>
          <div className="flex flex-wrap items-center gap-2">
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
            <Button
              variant={vista === "mes" ? "primary" : "secondary"}
              onClick={() => setDate(current, "mes")}
            >
              Mês
            </Button>
          </div>
        </div>
      </header>

      {vista !== "mes" ? (
        <div className="mb-8 -mx-1 overflow-x-auto px-1">
          <div className="flex min-w-max gap-2.5 md:min-w-0 md:grid md:grid-cols-7">
            {weekDays.map((day) => {
              const key = toInputDate(day);
              const selected = isSameDay(day, current);
              const count = countsByDay[key] || 0;
              return (
                <button
                  key={key}
                  type="button"
                  aria-pressed={selected}
                  aria-label={`${weekdayShort(day)} ${day.getDate()}, ${formatMonthYearUpper(day)}${selected ? ", selecionado" : ""}`}
                  onClick={() => setDate(day, "dia")}
                  className={`flex min-w-[3.35rem] flex-col items-center rounded-2xl px-2.5 py-3 transition duration-300 ${
                    selected
                      ? "scale-[1.02] bg-[var(--accent)] text-white shadow-[0_10px_24px_-12px_rgba(122,74,88,0.7)]"
                      : "bg-[var(--cream)] text-[var(--ink)] hover:bg-[var(--accent-soft)]"
                  }`}
                >
                  <span
                    className={`text-[11px] font-semibold tracking-wide ${
                      selected ? "text-white/90" : "text-[var(--muted)]"
                    }`}
                  >
                    {weekdayShort(day)}
                  </span>
                  <span className="mt-1 text-lg font-semibold tabular-nums">{day.getDate()}</span>
                  <span className="mt-2 flex h-1.5 gap-0.5">
                    {count > 0 ? (
                      Array.from({ length: Math.min(count, 3) }).map((_, i) => (
                        <span
                          key={i}
                          className={`h-1.5 w-1.5 rounded-full ${
                            selected
                              ? "bg-white/80"
                              : i % 2 === 0
                                ? "bg-[var(--sage)]"
                                : "bg-[var(--accent)]"
                          }`}
                        />
                      ))
                    ) : (
                      <span className="h-1.5 w-1.5" />
                    )}
                  </span>
                </button>
              );
            })}
          </div>
        </div>
      ) : null}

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
        <DayTimeline
          data={data}
          day={current}
          agendaReturn={agendaReturn}
          onEmptyHref={`/agenda/novo?data=${toInputDate(current)}`}
        />
      ) : null}
      {!loading && !error && data && vista === "semana" ? (
        <WeekBoard
          data={data}
          start={weekStart}
          agendaReturn={agendaReturn}
          onPickDay={(d) => setDate(d, "dia")}
        />
      ) : null}
      {!loading && !error && data && vista === "mes" ? (
        <MonthBoard
          data={data}
          month={current}
          today={today}
          agendaReturn={agendaReturn}
          onPickDay={(d) => setDate(d, "dia")}
        />
      ) : null}

      <Link
        href={`/agenda/novo?data=${toInputDate(current)}`}
        className="agenda-fab fixed bottom-8 right-5 z-30 flex h-14 w-14 items-center justify-center rounded-full bg-[var(--accent)] text-3xl leading-none text-white shadow-[0_12px_28px_-8px_rgba(122,74,88,0.65)] transition hover:scale-105 hover:bg-[var(--accent-deep)] md:bottom-10 md:right-10"
        aria-label="Novo agendamento"
      >
        +
      </Link>
    </div>
  );
}

function cardTone(status: AppointmentStatus, index: number): string {
  if (status === "concluido") return "bg-[var(--sage-soft)] border-transparent";
  if (status === "confirmado") return "bg-[var(--accent-soft)] border-transparent";
  if (status === "cancelado" || status === "no-show")
    return "bg-[var(--cream)] border-[var(--line)] opacity-70";
  const tones = [
    "bg-[var(--sage-soft)] border-transparent",
    "bg-[var(--panel)] border-[var(--line)]",
    "bg-[var(--accent)] border-transparent text-white",
    "bg-[var(--cream)] border-transparent",
  ];
  return tones[index % tones.length];
}

function markerDone(status: AppointmentStatus): boolean {
  return status === "concluido" || status === "confirmado";
}

function DayTimeline({
  data,
  day,
  agendaReturn,
  onEmptyHref,
}: {
  data: AgendaResponse;
  day: Date;
  agendaReturn: string;
  onEmptyHref: string;
}) {
  const items = [
    ...data.appointments
      .filter((a) => overlapsDay(parseLocal(a.startAt), parseLocal(a.endAt), day))
      .map((a) => ({
        kind: "appt" as const,
        start: parseLocal(a.startAt),
        end: parseLocal(a.endAt),
        a,
      })),
    ...data.blocks
      .filter((b) => overlapsDay(parseLocal(b.startAt), parseLocal(b.endAt), day))
      .map((b) => ({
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
        action={<ButtonLink href={onEmptyHref}>Novo agendamento</ButtonLink>}
      />
    );
  }

  let apptIndex = 0;

  return (
    <div>
      <ul className="relative space-y-4 before:absolute before:bottom-3 before:left-[11px] before:top-3 before:w-px before:bg-[var(--line)]">
        {items.map((item) => {
          if (item.kind === "block") {
            return (
              <li key={`b-${item.b.id}`} className="relative animate-rise pl-10">
                <span className="absolute left-0 top-5 flex h-6 w-6 items-center justify-center rounded-full border-2 border-[var(--line)] bg-[var(--bg)]">
                  <span className="h-2 w-2 rounded-full bg-[var(--muted)]" />
                </span>
                <div className="rounded-2xl bg-[var(--blush)]/50 px-4 py-4">
                  <div className="flex items-start justify-between gap-3">
                    <p className="text-base font-semibold text-[var(--ink)]">Bloqueio</p>
                    <span className="text-sm tabular-nums text-[var(--muted)]">
                      {formatTime(item.start)}
                    </span>
                  </div>
                  <p className="mt-1 text-sm text-[var(--muted)]">{item.b.reason}</p>
                </div>
              </li>
            );
          }

          const tone = cardTone(item.a.status, apptIndex++);
          const onAccent = tone.includes("bg-[var(--accent)]");
          const done = markerDone(item.a.status);

          return (
            <li key={item.a.id} className="relative animate-rise pl-10">
              <span
                className={`absolute left-0 top-5 flex h-6 w-6 items-center justify-center rounded-full border-2 bg-[var(--bg)] ${
                  done
                    ? "border-[var(--accent)] text-[var(--accent)]"
                    : "border-[var(--line)] text-transparent"
                }`}
              >
                {done ? (
                  <svg width="12" height="12" viewBox="0 0 12 12" aria-hidden>
                    <path
                      d="M2.5 6.2 4.8 8.5 9.5 3.5"
                      fill="none"
                      stroke="currentColor"
                      strokeWidth="1.8"
                      strokeLinecap="round"
                      strokeLinejoin="round"
                    />
                  </svg>
                ) : (
                  <span className="h-2 w-2 rounded-full bg-[var(--line)]" />
                )}
              </span>
              <Link
                href={appointmentHref(item.a.id, agendaReturn)}
                className={`block rounded-2xl border px-4 py-4 transition hover:brightness-[0.98] ${tone}`}
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="min-w-0">
                    <p
                      className={`text-base font-semibold md:text-lg ${onAccent ? "text-white" : ""}`}
                    >
                      {item.a.clientName}
                    </p>
                    <p
                      className={`mt-1 text-sm ${
                        onAccent ? "text-white" : "text-[var(--muted)]"
                      }`}
                    >
                      {item.a.procedureName}
                      <span className="mx-1.5 opacity-60">·</span>
                      {formatTime(item.start)} – {formatTime(item.end)}
                    </p>
                  </div>
                  <span
                    className={`shrink-0 text-sm font-semibold tabular-nums ${
                      onAccent ? "text-white" : "text-[var(--ink)]"
                    }`}
                  >
                    {formatTime(item.start)}
                  </span>
                </div>
                <div className="mt-3 flex flex-wrap items-center gap-2">
                  <span
                    className={`inline-flex items-center gap-1.5 text-xs font-medium ${
                      onAccent ? "text-white" : "text-[var(--muted)]"
                    }`}
                  >
                    <span
                      className={`h-2 w-2 rounded-full ${
                        onAccent ? "bg-white" : "bg-[var(--sage)]"
                      }`}
                    />
                    {item.a.status}
                  </span>
                  <span className={`text-xs ${onAccent ? "text-white" : "text-[var(--muted)]"}`}>
                    WA: {item.a.reminderStatus}
                  </span>
                </div>
              </Link>
            </li>
          );
        })}
      </ul>
      <p className="mt-8 text-center text-sm font-medium tracking-wide text-[var(--accent)]">
        Fim da agenda deste dia
      </p>
    </div>
  );
}

function WeekBoard({
  data,
  start,
  agendaReturn,
  onPickDay,
}: {
  data: AgendaResponse;
  start: Date;
  agendaReturn: string;
  onPickDay: (d: Date) => void;
}) {
  const days = Array.from({ length: 7 }, (_, i) => addDays(start, i));
  return (
    <div className="-mx-1 overflow-x-auto px-1">
      <div className="grid min-w-0 grid-cols-2 gap-3 sm:grid-cols-3 md:grid-cols-4 xl:min-w-[980px] xl:grid-cols-7">
        {days.map((day) => {
          const key = toInputDate(day);
          const appts = data.appointments.filter((a) =>
            overlapsDay(parseLocal(a.startAt), parseLocal(a.endAt), day),
          );
          const blocks = data.blocks.filter((b) =>
            overlapsDay(parseLocal(b.startAt), parseLocal(b.endAt), day),
          );
          return (
            <div
              key={key}
              className="min-h-48 min-w-0 rounded-2xl border border-[var(--line)] bg-[var(--panel)]/80 p-3"
            >
              <div className="mb-3 flex w-full items-center justify-between gap-1">
                <button
                  type="button"
                  onClick={() => onPickDay(day)}
                  className="truncate text-left text-sm font-semibold tracking-wide text-[var(--muted)]"
                >
                  {weekdayShort(day)} {day.getDate()}
                </button>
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
                    className="truncate rounded-xl bg-[var(--blush)]/55 px-2.5 py-2 text-sm text-[var(--muted)]"
                  >
                    {formatTime(parseLocal(b.startAt))} {b.reason}
                  </div>
                ))}
                {appts.map((a, i) => (
                  <Link
                    key={a.id}
                    href={appointmentHref(a.id, agendaReturn)}
                    className={`block truncate rounded-xl px-2.5 py-2 text-sm font-medium ${
                      i % 3 === 2
                        ? "bg-[var(--accent)] text-white"
                        : i % 3 === 0
                          ? "bg-[var(--sage-soft)]"
                          : "bg-[var(--accent-soft)]"
                    }`}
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

const WEEKDAY_HEADERS = ["SEG", "TER", "QUA", "QUI", "SEX", "SÁB", "DOM"];

function MonthBoard({
  data,
  month,
  today,
  agendaReturn,
  onPickDay,
}: {
  data: AgendaResponse;
  month: Date;
  today: Date;
  agendaReturn: string;
  onPickDay: (d: Date) => void;
}) {
  const cells = monthGrid(month);
  const monthHasItems = cells.some((day) => {
    if (!isSameMonth(day, month)) return false;
    return (
      data.appointments.some((a) => overlapsDay(parseLocal(a.startAt), parseLocal(a.endAt), day)) ||
      data.blocks.some((b) => overlapsDay(parseLocal(b.startAt), parseLocal(b.endAt), day))
    );
  });

  return (
    <div>
      <div className="mb-2 grid grid-cols-7 gap-1.5 text-center text-[10px] font-semibold tracking-wide text-[var(--muted)] md:gap-2 md:text-xs">
        {WEEKDAY_HEADERS.map((label) => (
          <span key={label}>{label}</span>
        ))}
      </div>
      <div className="grid grid-cols-7 gap-1.5 md:gap-2" role="grid" aria-label="Agenda do mês">
        {cells.map((day) => {
          const key = toInputDate(day);
          const inMonth = isSameMonth(day, month);
          const isToday = isSameDay(day, today);
          const appts = data.appointments
            .filter((a) => overlapsDay(parseLocal(a.startAt), parseLocal(a.endAt), day))
            .sort((a, b) => parseLocal(a.startAt).getTime() - parseLocal(b.startAt).getTime());
          const blocks = data.blocks.filter((b) =>
            overlapsDay(parseLocal(b.startAt), parseLocal(b.endAt), day),
          );
          const shown =
            Math.min(blocks.length, 1) + Math.min(appts.length, blocks.length > 0 ? 1 : 2);
          const extra = Math.max(0, appts.length + blocks.length - shown);
          const mobileTimes = appts.slice(0, 2);
          const mobileExtra = Math.max(0, appts.length - mobileTimes.length);
          return (
            <div
              key={key}
              role="gridcell"
              onClick={() => onPickDay(day)}
              className={`flex min-h-[5.4rem] min-w-0 cursor-pointer flex-col rounded-2xl border p-1.5 md:min-h-28 md:p-2.5 ${
                isToday
                  ? "border-transparent bg-[var(--accent-soft)] shadow-[0_10px_24px_-16px_rgba(122,74,88,0.55)]"
                  : inMonth
                    ? "border-[var(--line)] bg-[var(--panel)]/80"
                    : "border-transparent bg-[var(--cream)]/55"
              }`}
            >
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  onPickDay(day);
                }}
                aria-label={`${weekdayShort(day)} ${day.getDate()}, ${formatMonthYearUpper(day)}${isToday ? ", hoje" : ""}`}
                className={`mb-1 flex h-7 w-7 items-center justify-center self-start rounded-full text-sm font-semibold tabular-nums md:h-8 md:w-8 ${
                  isToday
                    ? "bg-[var(--accent)] text-white"
                    : inMonth
                      ? "text-[var(--ink)] hover:bg-[var(--accent-soft)]"
                      : "text-[var(--muted)]/60"
                }`}
              >
                {day.getDate()}
              </button>
              <div className="flex min-h-0 flex-1 flex-col gap-0.5 md:hidden">
                {mobileTimes.map((a) => (
                  <Link
                    key={a.id}
                    href={appointmentHref(a.id, agendaReturn)}
                    onClick={(e) => e.stopPropagation()}
                    className={`truncate rounded-md px-1 py-0.5 text-[10px] font-semibold tabular-nums ${
                      inMonth ? "bg-[var(--sage-soft)] text-[var(--ink)]" : "text-[var(--muted)]"
                    }`}
                  >
                    {formatTime(parseLocal(a.startAt))}
                  </Link>
                ))}
                {appts.length === 0 && blocks.length > 0 ? (
                  <p className="truncate px-1 text-[10px] text-[var(--muted)]">bloqueio</p>
                ) : null}
                {mobileExtra > 0 ? (
                  <p className="px-1 text-[10px] font-medium text-[var(--accent)]">+{mobileExtra}</p>
                ) : null}
              </div>
              <div className="hidden min-h-0 flex-1 flex-col gap-1 md:flex">
                {blocks.slice(0, 1).map((b) => (
                  <button
                    key={b.id}
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      onPickDay(day);
                    }}
                    className="truncate rounded-lg bg-[var(--blush)]/55 px-1.5 py-1 text-left text-xs text-[var(--muted)]"
                  >
                    {formatTime(parseLocal(b.startAt))} {b.reason}
                  </button>
                ))}
                {appts.slice(0, blocks.length > 0 ? 1 : 2).map((a, i) => (
                  <Link
                    key={a.id}
                    href={appointmentHref(a.id, agendaReturn)}
                    onClick={(e) => e.stopPropagation()}
                    className={`truncate rounded-lg px-1.5 py-1 text-xs font-medium ${
                      i % 3 === 2
                        ? "bg-[var(--accent)] text-white"
                        : i % 3 === 0
                          ? "bg-[var(--sage-soft)] text-[var(--ink)]"
                          : "bg-[var(--accent-soft)] text-[var(--ink)]"
                    }`}
                  >
                    {formatTime(parseLocal(a.startAt))} {a.clientName.split(" ")[0]}
                  </Link>
                ))}
                {extra > 0 ? (
                  <button
                    type="button"
                    onClick={(e) => {
                      e.stopPropagation();
                      onPickDay(day);
                    }}
                    className="text-left text-[10px] font-medium text-[var(--accent)]"
                  >
                    +{extra} mais
                  </button>
                ) : null}
              </div>
            </div>
          );
        })}
      </div>
      {!monthHasItems ? (
        <p className="mt-6 text-center text-sm text-[var(--muted)]">Nenhum horário neste mês</p>
      ) : null}
    </div>
  );
}
