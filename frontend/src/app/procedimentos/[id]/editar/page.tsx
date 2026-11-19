"use client";

import { FormEvent, useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { Procedure } from "@/lib/types";
import { Alert, Button, ButtonLink, Field, PageHeader, SkeletonList, inputClass } from "@/components/ui";

export default function EditarProcedimentoPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const [loading, setLoading] = useState(true);
  const [name, setName] = useState("");
  const [category, setCategory] = useState("");
  const [durationMinutes, setDurationMinutes] = useState(60);
  const [basePrice, setBasePrice] = useState("");
  const [active, setActive] = useState(true);
  const [internalNotes, setInternalNotes] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    api<Procedure>(`/api/procedures/${id}`)
      .then((p) => {
        setName(p.name);
        setCategory(p.category || "");
        setDurationMinutes(p.durationMinutes);
        setBasePrice(p.basePrice == null ? "" : String(p.basePrice));
        setActive(p.active);
        setInternalNotes(p.internalNotes || "");
      })
      .catch(() => setError("Não foi possível carregar"))
      .finally(() => setLoading(false));
  }, [id]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      await api(`/api/procedures/${id}`, {
        method: "PUT",
        body: JSON.stringify({
          name,
          category: category || null,
          durationMinutes: Number(durationMinutes),
          basePrice: basePrice === "" ? null : Number(basePrice),
          active,
          internalNotes: internalNotes || null,
        }),
      });
      router.push("/procedimentos");
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setSaving(false);
    }
  }

  async function deactivate() {
    setSaving(true);
    try {
      await api(`/api/procedures/${id}/deactivate`, { method: "POST" });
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
      <PageHeader title="Editar procedimento" actions={<ButtonLink href="/procedimentos" variant="ghost">Cancelar</ButtonLink>} />
      <form onSubmit={onSubmit} className="space-y-4">
        <Field label="Nome*">
          <input className={inputClass} value={name} onChange={(e) => setName(e.target.value)} required />
        </Field>
        <Field label="Categoria">
          <input className={inputClass} value={category} onChange={(e) => setCategory(e.target.value)} />
        </Field>
        <Field label="Duração* (min)">
          <input className={inputClass} type="number" min={5} value={durationMinutes} onChange={(e) => setDurationMinutes(Number(e.target.value))} required />
        </Field>
        <Field label="Preço base" hint="Informativo — sem cobrança no MVP">
          <input className={inputClass} type="number" step="0.01" min={0} value={basePrice} onChange={(e) => setBasePrice(e.target.value)} />
        </Field>
        <label className="flex items-center gap-2 text-sm">
          <input type="checkbox" checked={active} onChange={(e) => setActive(e.target.checked)} />
          Ativo
        </label>
        <Field label="Notas internas">
          <textarea className={inputClass} rows={3} value={internalNotes} onChange={(e) => setInternalNotes(e.target.value)} />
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
