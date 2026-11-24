"use client";

import { FormEvent, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { Procedure } from "@/lib/types";
import { Alert, Button, ButtonLink, Field, PageHeader, inputClass } from "@/components/ui";

export default function NovoModeloPacotePage() {
  const router = useRouter();
  const [name, setName] = useState("");
  const [sessionCount, setSessionCount] = useState(8);
  const [procedureId, setProcedureId] = useState("");
  const [notes, setNotes] = useState("");
  const [active, setActive] = useState(true);
  const [procedures, setProcedures] = useState<Procedure[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    api<Procedure[]>("/api/procedures?active=true")
      .then(setProcedures)
      .catch(() => setProcedures([]));
  }, []);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      const created = await api<{ id: string }>("/api/packages", {
        method: "POST",
        body: JSON.stringify({
          name,
          sessionCount: Number(sessionCount),
          procedureId: procedureId || null,
          notes: notes || null,
          active,
        }),
      });
      router.push(`/pacotes/modelos/${created.id}/editar`);
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="animate-rise max-w-xl">
      <PageHeader
        title="Novo modelo"
        actions={<ButtonLink href="/pacotes/modelos" variant="ghost">Cancelar</ButtonLink>}
      />
      <form onSubmit={onSubmit} className="space-y-4">
        <Field label="Nome*">
          <input className={inputClass} value={name} onChange={(e) => setName(e.target.value)} required />
        </Field>
        <Field label="Quantidade de sessões*" hint="Ex.: 8 sessões semanais ≈ 2 meses">
          <input
            className={inputClass}
            type="number"
            min={1}
            value={sessionCount}
            onChange={(e) => setSessionCount(Number(e.target.value))}
            required
          />
        </Field>
        <Field label="Procedimento vinculado">
          <select className={inputClass} value={procedureId} onChange={(e) => setProcedureId(e.target.value)}>
            <option value="">Nenhum</option>
            {procedures.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name}
              </option>
            ))}
          </select>
        </Field>
        <label className="flex items-center gap-2 text-sm">
          <input type="checkbox" checked={active} onChange={(e) => setActive(e.target.checked)} />
          Ativo
        </label>
        <Field label="Notas">
          <textarea className={inputClass} rows={3} value={notes} onChange={(e) => setNotes(e.target.value)} />
        </Field>
        {error ? <Alert tone="error">{error}</Alert> : null}
        <Button type="submit" disabled={saving}>{saving ? "Salvando…" : "Salvar"}</Button>
      </form>
    </div>
  );
}
