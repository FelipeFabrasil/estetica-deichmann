"use client";

import { FormEvent, useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { Appointment, Client, Procedure, Professional } from "@/lib/types";
import { parseLocal, toInputDate, toInputTime } from "@/lib/format";
import { Alert, Button, ButtonLink, Field, PageHeader, SkeletonList, inputClass } from "@/components/ui";

export default function EditarAgendamentoPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const [loading, setLoading] = useState(true);
  const [clients, setClients] = useState<Client[]>([]);
  const [procedures, setProcedures] = useState<Procedure[]>([]);
  const [professionals, setProfessionals] = useState<Professional[]>([]);
  const [clientId, setClientId] = useState("");
  const [professionalId, setProfessionalId] = useState("");
  const [procedureId, setProcedureId] = useState("");
  const [duration, setDuration] = useState(60);
  const [date, setDate] = useState("");
  const [time, setTime] = useState("");
  const [observations, setObservations] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    Promise.all([
      api<Appointment>(`/api/appointments/${id}`),
      api<Client[]>("/api/clients"),
      api<Procedure[]>("/api/procedures"),
      api<Professional[]>("/api/professionals?active=true"),
    ])
      .then(([a, c, p, pros]) => {
        setClients(c);
        setProcedures(p);
        const withCurrent =
          a.professionalId && !pros.some((x) => x.id === a.professionalId)
            ? [
                ...pros,
                {
                  id: a.professionalId,
                  name: a.professionalName,
                  active: false,
                  workHours: [],
                  blocks: [],
                } satisfies Professional,
              ]
            : pros;
        setProfessionals(withCurrent);
        setClientId(a.clientId);
        setProfessionalId(a.professionalId);
        setProcedureId(a.procedureId);
        setDuration(a.durationMinutes);
        const start = parseLocal(a.startAt);
        setDate(toInputDate(start));
        setTime(toInputTime(start));
        setObservations(a.observations || "");
      })
      .catch(() => setError("Não foi possível carregar"))
      .finally(() => setLoading(false));
  }, [id]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      await api(`/api/appointments/${id}`, {
        method: "PUT",
        body: JSON.stringify({
          clientId,
          procedureId,
          professionalId,
          startAt: `${date}T${time}:00`,
          durationMinutes: Number(duration),
          observations: observations || null,
        }),
      });
      router.push(`/agenda/${id}`);
    } catch (err) {
      setError((err as ApiError).message || "Falha ao remarcar");
    } finally {
      setSaving(false);
    }
  }

  if (loading) return <SkeletonList />;

  return (
    <div className="animate-rise max-w-xl">
      <PageHeader
        title="Remarcar"
        actions={<ButtonLink href={`/agenda/${id}`} variant="ghost">Cancelar</ButtonLink>}
      />
      <form onSubmit={onSubmit} className="space-y-4">
        <Field label="Cliente">
          <select className={inputClass} value={clientId} onChange={(e) => setClientId(e.target.value)} required>
            {clients.map((c) => (
              <option key={c.id} value={c.id}>{c.name}</option>
            ))}
          </select>
        </Field>
        <Field label="Profissional">
          <select
            className={inputClass}
            value={professionalId}
            onChange={(e) => setProfessionalId(e.target.value)}
            required
          >
            {professionals.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name}
                {p.active ? "" : " (inativo)"}
              </option>
            ))}
          </select>
        </Field>
        <Field label="Procedimento">
          <select className={inputClass} value={procedureId} onChange={(e) => setProcedureId(e.target.value)} required>
            {procedures.map((p) => (
              <option key={p.id} value={p.id}>{p.name}</option>
            ))}
          </select>
        </Field>
        <Field label="Duração (min)">
          <input className={inputClass} type="number" min={5} value={duration} onChange={(e) => setDuration(Number(e.target.value))} required />
        </Field>
        <div className="grid grid-cols-2 gap-3">
          <Field label="Data">
            <input className={inputClass} type="date" value={date} onChange={(e) => setDate(e.target.value)} required />
          </Field>
          <Field label="Horário">
            <input className={inputClass} type="time" value={time} onChange={(e) => setTime(e.target.value)} required />
          </Field>
        </div>
        <Field label="Observações">
          <textarea className={inputClass} rows={3} value={observations} onChange={(e) => setObservations(e.target.value)} />
        </Field>
        {error ? <Alert tone="error">{error}</Alert> : null}
        <Button type="submit" disabled={saving}>{saving ? "Salvando…" : "Salvar"}</Button>
      </form>
    </div>
  );
}
