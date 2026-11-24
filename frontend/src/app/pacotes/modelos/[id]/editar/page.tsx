"use client";

import { FormEvent, useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { PackageTemplate, Procedure } from "@/lib/types";
import { Alert, Button, ButtonLink, Field, PageHeader, SkeletonList, inputClass } from "@/components/ui";

export default function EditarModeloPacotePage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const [loading, setLoading] = useState(true);
  const [name, setName] = useState("");
  const [sessionCount, setSessionCount] = useState(8);
  const [procedureId, setProcedureId] = useState("");
  const [notes, setNotes] = useState("");
  const [active, setActive] = useState(true);
  const [procedures, setProcedures] = useState<Procedure[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    Promise.all([
      api<PackageTemplate>(`/api/packages/${id}`),
      api<Procedure[]>("/api/procedures?active=true"),
    ])
      .then(([pkg, procs]) => {
        setName(pkg.name);
        setSessionCount(pkg.sessionCount);
        setProcedureId(pkg.procedureId || "");
        setNotes(pkg.notes || "");
        setActive(pkg.active);
        setProcedures(procs);
      })
      .catch(() => setError("Não foi possível carregar"))
      .finally(() => setLoading(false));
  }, [id]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      await api(`/api/packages/${id}`, {
        method: "PUT",
        body: JSON.stringify({
          name,
          sessionCount: Number(sessionCount),
          procedureId: procedureId || null,
          notes: notes || null,
          active,
        }),
      });
      router.push("/pacotes/modelos");
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setSaving(false);
    }
  }

  async function deactivate() {
    setSaving(true);
    try {
      await api(`/api/packages/${id}/deactivate`, { method: "POST" });
      setActive(false);
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setSaving(false);
    }
  }

  if (loading) return <SkeletonList />;

  return (
    <div className="animate-rise max-w-xl">
      <PageHeader
        title="Editar modelo"
        actions={<ButtonLink href="/pacotes/modelos" variant="ghost">Cancelar</ButtonLink>}
      />
      <form onSubmit={onSubmit} className="space-y-4">
        <Field label="Nome*">
          <input className={inputClass} value={name} onChange={(e) => setName(e.target.value)} required />
        </Field>
        <Field label="Quantidade de sessões*">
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
        <div className="flex flex-wrap gap-2">
          <Button type="submit" disabled={saving}>{saving ? "Salvando…" : "Salvar"}</Button>
          {active ? (
            <Button type="button" variant="secondary" disabled={saving} onClick={deactivate}>
              Inativar
            </Button>
          ) : null}
        </div>
      </form>
    </div>
  );
}
