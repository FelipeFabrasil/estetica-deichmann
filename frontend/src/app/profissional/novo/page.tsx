"use client";

import { FormEvent, useState } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { WorkHours } from "@/lib/types";
import { DAY_NAMES } from "@/lib/format";
import { Alert, Button, ButtonLink, Field, PageHeader, inputClass } from "@/components/ui";

const DEFAULT_HOURS: WorkHours[] = [1, 2, 3, 4, 5, 6, 7].map((day) => ({
  dayOfWeek: day,
  startTime: "09:00",
  endTime: "18:00",
  active: day <= 5,
}));

export default function NovoProfissionalPage() {
  const router = useRouter();
  const [name, setName] = useState("");
  const [active, setActive] = useState(true);
  const [workHours, setWorkHours] = useState<WorkHours[]>(DEFAULT_HOURS);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      const created = await api<{ id: string }>("/api/professionals", {
        method: "POST",
        body: JSON.stringify({ name, active, workHours }),
      });
      router.push(`/profissional/${created.id}/editar`);
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="animate-rise max-w-2xl">
      <PageHeader
        title="Novo profissional"
        actions={
          <ButtonLink href="/profissional" variant="ghost">
            Cancelar
          </ButtonLink>
        }
      />
      <form onSubmit={onSubmit} className="space-y-6">
        <Field label="Nome*">
          <input
            className={inputClass}
            value={name}
            onChange={(e) => setName(e.target.value)}
            required
          />
        </Field>
        <label className="flex items-center gap-2 text-sm">
          <input
            type="checkbox"
            checked={active}
            onChange={(e) => setActive(e.target.checked)}
          />
          Ativo
        </label>

        <div>
          <h2 className="font-display text-xl mb-3">Horários de trabalho</h2>
          <div className="space-y-2">
            {workHours.map((h, idx) => (
              <div
                key={h.dayOfWeek}
                className="grid grid-cols-[110px_1fr_1fr_auto] gap-2 items-center"
              >
                <span className="text-sm">{DAY_NAMES[h.dayOfWeek]}</span>
                <input
                  className={inputClass}
                  type="time"
                  value={h.startTime}
                  disabled={!h.active}
                  onChange={(e) => {
                    const next = [...workHours];
                    next[idx] = { ...h, startTime: e.target.value };
                    setWorkHours(next);
                  }}
                />
                <input
                  className={inputClass}
                  type="time"
                  value={h.endTime}
                  disabled={!h.active}
                  onChange={(e) => {
                    const next = [...workHours];
                    next[idx] = { ...h, endTime: e.target.value };
                    setWorkHours(next);
                  }}
                />
                <label className="text-sm flex items-center gap-1">
                  <input
                    type="checkbox"
                    checked={h.active}
                    onChange={(e) => {
                      const next = [...workHours];
                      next[idx] = { ...h, active: e.target.checked };
                      setWorkHours(next);
                    }}
                  />
                  Ativo
                </label>
              </div>
            ))}
          </div>
        </div>

        {error ? <Alert tone="error">{error}</Alert> : null}
        <Button type="submit" disabled={saving}>
          {saving ? "Salvando…" : "Salvar"}
        </Button>
      </form>
    </div>
  );
}
