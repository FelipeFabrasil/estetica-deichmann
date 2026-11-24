"use client";

import { FormEvent, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { Client, Procedure, Professional } from "@/lib/types";
import {
  addDays,
  formatDateLong,
  formatMonthYearUpper,
  isSameDay,
  parseLocal,
  toInputDate,
  weekdayShort,
} from "@/lib/format";
import { Alert, Field, inputClass } from "@/components/ui";

const TIME_OPTIONS = Array.from({ length: 28 }, (_, i) => {
  const hour = 7 + Math.floor(i / 2);
  const min = i % 2 === 0 ? "00" : "30";
  return `${String(hour).padStart(2, "0")}:${min}`;
});

export default function NovoAgendamentoPage() {
  const router = useRouter();
  const search = useSearchParams();
  const presetDate = search.get("data") || toInputDate(new Date());
  const presetClient = search.get("cliente") || "";
  const presetProfessional = search.get("profissional") || "";

  const [clients, setClients] = useState<Client[]>([]);
  const [procedures, setProcedures] = useState<Procedure[]>([]);
  const [professionals, setProfessionals] = useState<Professional[]>([]);
  const [clientId, setClientId] = useState(presetClient);
  const [professionalId, setProfessionalId] = useState(presetProfessional);
  const [procedureId, setProcedureId] = useState("");
  const [duration, setDuration] = useState(60);
  const [date, setDate] = useState(presetDate);
  const [time, setTime] = useState("09:00");
  const [observations, setObservations] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [calMonth, setCalMonth] = useState(() => {
    const d = parseLocal(`${presetDate}T12:00:00`);
    return new Date(d.getFullYear(), d.getMonth(), 1);
  });

  useEffect(() => {
    Promise.all([
      api<Client[]>("/api/clients"),
      api<Procedure[]>("/api/procedures?active=true"),
      api<Professional[]>("/api/professionals?active=true"),
    ]).then(([c, p, pros]) => {
      setClients(c);
      setProcedures(p);
      setProfessionals(pros);
      if (!presetClient && c[0]) setClientId(c[0].id);
      if (!presetProfessional && pros[0]) setProfessionalId(pros[0].id);
      if (p[0]) {
        setProcedureId(p[0].id);
        setDuration(p[0].durationMinutes);
      }
    });
  }, [presetClient, presetProfessional]);

  function onProcedureChange(id: string) {
    setProcedureId(id);
    const p = procedures.find((x) => x.id === id);
    if (p) setDuration(p.durationMinutes);
  }

  const selectedDate = useMemo(() => parseLocal(`${date}T12:00:00`), [date]);
  const calendarCells = useMemo(() => buildCalendar(calMonth), [calMonth]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      const startAt = `${date}T${time}:00`;
      const created = await api<{ id: string }>("/api/appointments", {
        method: "POST",
        body: JSON.stringify({
          clientId,
          procedureId,
          professionalId,
          startAt,
          durationMinutes: Number(duration),
          observations: observations || null,
        }),
      });
      router.push(`/agenda/${created.id}`);
    } catch (err) {
      setError((err as ApiError).message || "Falha ao salvar");
    } finally {
      setSaving(false);
    }
  }

  const weekdayLabel = weekdayShort(selectedDate);
  const dayNum = selectedDate.getDate();
  const monthShort = formatMonthYearUpper(selectedDate).split(" ")[0].slice(0, 3);

  return (
    <div className="agenda-surface animate-rise mx-auto max-w-lg pb-10">
      <div className="mb-8 flex items-center justify-between">
        <Link
          href={`/agenda?data=${date}`}
          className="flex h-10 w-10 items-center justify-center rounded-full text-2xl text-[var(--ink)] hover:bg-black/[0.04]"
          aria-label="Fechar"
        >
          ×
        </Link>
        <h1 className="text-sm font-semibold tracking-[0.2em] text-[var(--ink)]">
          NOVO AGENDAMENTO
        </h1>
        <span className="w-10" />
      </div>

      <form onSubmit={onSubmit} className="space-y-6">
        <Field label="Cliente">
          <div className="flex gap-2">
            <select
              className={inputClass}
              value={clientId}
              onChange={(e) => setClientId(e.target.value)}
              required
            >
              <option value="">Selecione…</option>
              {clients.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name} · {c.whatsapp}
                </option>
              ))}
            </select>
            <Link
              href="/clientes/novo"
              className="inline-flex shrink-0 items-center rounded-lg border border-[var(--line)] bg-white px-3 text-sm text-[var(--ink)]"
            >
              + Novo
            </Link>
          </div>
        </Field>

        <Field label="Profissional">
          <select
            className={inputClass}
            value={professionalId}
            onChange={(e) => setProfessionalId(e.target.value)}
            required
          >
            <option value="">Selecione…</option>
            {professionals.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name}
              </option>
            ))}
          </select>
        </Field>

        <Field label="Procedimento">
          <select
            className={inputClass}
            value={procedureId}
            onChange={(e) => onProcedureChange(e.target.value)}
            required
          >
            <option value="">Selecione…</option>
            {procedures.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name} ({p.durationMinutes} min)
              </option>
            ))}
          </select>
        </Field>

        <Field label="Duração (min)">
          <input
            className={inputClass}
            type="number"
            min={5}
            value={duration}
            onChange={(e) => setDuration(Number(e.target.value))}
            required
          />
        </Field>

        <div className="grid grid-cols-[1.35fr_0.85fr] gap-4">
          <div>
            <p className="mb-2 text-sm text-[var(--muted)]">
              Data ·{" "}
              <span className="font-medium text-[var(--ink)]">
                {weekdayLabel}, {dayNum} {monthShort.toLowerCase()}
              </span>
            </p>
            <div className="rounded-2xl border border-[var(--line)] bg-[var(--panel)]/80 p-3">
              <div className="mb-2 flex items-center justify-between">
                <button
                  type="button"
                  className="rounded-lg px-2 py-1 text-sm text-[var(--muted)] hover:bg-black/[0.04]"
                  aria-label="Mês anterior"
                  onClick={() =>
                    setCalMonth(new Date(calMonth.getFullYear(), calMonth.getMonth() - 1, 1))
                  }
                >
                  ◀
                </button>
                <p className="text-xs font-semibold tracking-wide text-[var(--ink)]">
                  {formatMonthYearUpper(calMonth)}
                </p>
                <button
                  type="button"
                  className="rounded-lg px-2 py-1 text-sm text-[var(--muted)] hover:bg-black/[0.04]"
                  aria-label="Próximo mês"
                  onClick={() =>
                    setCalMonth(new Date(calMonth.getFullYear(), calMonth.getMonth() + 1, 1))
                  }
                >
                  ▶
                </button>
              </div>
              <div className="mb-1 grid grid-cols-7 gap-1 text-center text-[10px] font-medium text-[var(--muted)]">
                {["S", "T", "Q", "Q", "S", "S", "D"].map((d, i) => (
                  <span key={`${d}-${i}`}>{d}</span>
                ))}
              </div>
              <div className="grid grid-cols-7 gap-1" role="grid" aria-label="Calendário">
                {calendarCells.map((cell, i) => {
                  if (!cell) return <span key={`e-${i}`} />;
                  const selected = isSameDay(cell, selectedDate);
                  const inMonth = cell.getMonth() === calMonth.getMonth();
                  const label = formatDateLong(cell);
                  return (
                    <button
                      key={toInputDate(cell)}
                      type="button"
                      role="gridcell"
                      aria-label={selected ? `${label}, selecionada` : label}
                      aria-pressed={selected}
                      onClick={() => setDate(toInputDate(cell))}
                      className={`aspect-square rounded-xl text-sm transition ${
                        selected
                          ? "bg-[var(--accent)] font-semibold text-white"
                          : inMonth
                            ? "text-[var(--ink)] hover:bg-[var(--accent-soft)]"
                            : "text-[var(--muted)]/50"
                      }`}
                    >
                      {cell.getDate()}
                    </button>
                  );
                })}
              </div>
            </div>
          </div>

          <div>
            <p className="mb-2 text-sm text-[var(--muted)]">
              Horário · <span className="font-medium text-[var(--ink)]">{time}</span>
            </p>
            <label className="mb-2 block">
              <span className="sr-only">Horário exato</span>
              <input
                className={inputClass}
                type="time"
                value={time}
                onChange={(e) => setTime(e.target.value)}
                required
              />
            </label>
            <div
              className="h-[220px] overflow-y-auto rounded-2xl border border-[var(--line)] bg-[var(--panel)]/80 py-2"
              role="listbox"
              aria-label="Atalhos de horário"
            >
              {TIME_OPTIONS.map((t) => {
                const selected = t === time;
                return (
                  <button
                    key={t}
                    type="button"
                    role="option"
                    aria-selected={selected}
                    aria-pressed={selected}
                    onClick={() => setTime(t)}
                    className={`block w-full px-3 py-2 text-center text-base tabular-nums transition ${
                      selected
                        ? "font-semibold text-[var(--accent)]"
                        : "text-[var(--muted)] hover:text-[var(--ink)]"
                    }`}
                  >
                    {t}
                  </button>
                );
              })}
            </div>
          </div>
        </div>

        <Field label="Observações">
          <textarea
            className={`${inputClass} min-h-[96px]`}
            rows={3}
            value={observations}
            onChange={(e) => setObservations(e.target.value)}
            placeholder="Anotações para o atendimento…"
          />
        </Field>

        {error ? <Alert tone="error">{error}</Alert> : null}

        <button
          type="submit"
          disabled={saving}
          className="w-full rounded-full bg-[var(--accent)] px-6 py-4 text-sm font-semibold tracking-[0.16em] text-white shadow-[0_12px_28px_-10px_rgba(122,74,88,0.55)] transition hover:bg-[var(--accent-deep)] disabled:opacity-50"
        >
          {saving ? "SALVANDO…" : "CRIAR AGENDAMENTO"}
        </button>
      </form>
    </div>
  );
}

function buildCalendar(monthStart: Date): (Date | null)[] {
  const year = monthStart.getFullYear();
  const month = monthStart.getMonth();
  const first = new Date(year, month, 1);
  // Monday-first index
  const startPad = (first.getDay() + 6) % 7;
  const daysInMonth = new Date(year, month + 1, 0).getDate();
  const cells: (Date | null)[] = [];
  for (let i = 0; i < startPad; i++) {
    cells.push(addDays(first, i - startPad));
  }
  for (let d = 1; d <= daysInMonth; d++) {
    cells.push(new Date(year, month, d));
  }
  while (cells.length % 7 !== 0) {
    const last = cells[cells.length - 1] as Date;
    cells.push(addDays(last, 1));
  }
  return cells;
}
