"use client";

import { FormEvent, useEffect, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { Client, Procedure } from "@/lib/types";
import { Alert, Button, ButtonLink, Field, PageHeader, inputClass } from "@/components/ui";

export default function NovoAgendamentoPage() {
  const router = useRouter();
  const search = useSearchParams();
  const presetDate = search.get("data") || "";
  const presetClient = search.get("cliente") || "";

  const [clients, setClients] = useState<Client[]>([]);
  const [procedures, setProcedures] = useState<Procedure[]>([]);
  const [clientId, setClientId] = useState(presetClient);
  const [procedureId, setProcedureId] = useState("");
  const [duration, setDuration] = useState(60);
  const [date, setDate] = useState(presetDate);
  const [time, setTime] = useState("09:00");
  const [observations, setObservations] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    Promise.all([
      api<Client[]>("/api/clients"),
      api<Procedure[]>("/api/procedures?active=true"),
    ]).then(([c, p]) => {
      setClients(c);
      setProcedures(p);
      if (!presetClient && c[0]) setClientId(c[0].id);
      if (p[0]) {
        setProcedureId(p[0].id);
        setDuration(p[0].durationMinutes);
      }
    });
  }, [presetClient]);

  function onProcedureChange(id: string) {
    setProcedureId(id);
    const p = procedures.find((x) => x.id === id);
    if (p) setDuration(p.durationMinutes);
  }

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

  return (
    <div className="animate-rise max-w-xl">
      <PageHeader
        title="Novo agendamento"
        actions={<ButtonLink href="/agenda" variant="ghost">Cancelar</ButtonLink>}
      />
      <form onSubmit={onSubmit} className="space-y-4">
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
            <ButtonLink href="/clientes/novo" variant="secondary">
              + Novo
            </ButtonLink>
          </div>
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
        <div className="grid grid-cols-2 gap-3">
          <Field label="Data">
            <input
              className={inputClass}
              type="date"
              value={date}
              onChange={(e) => setDate(e.target.value)}
              required
            />
          </Field>
          <Field label="Horário">
            <input
              className={inputClass}
              type="time"
              value={time}
              onChange={(e) => setTime(e.target.value)}
              required
            />
          </Field>
        </div>
        <Field label="Observações">
          <textarea
            className={inputClass}
            rows={3}
            value={observations}
            onChange={(e) => setObservations(e.target.value)}
          />
        </Field>
        {error ? <Alert tone="error">{error}</Alert> : null}
        <Button type="submit" disabled={saving}>
          {saving ? "Salvando…" : "Salvar"}
        </Button>
      </form>
    </div>
  );
}
