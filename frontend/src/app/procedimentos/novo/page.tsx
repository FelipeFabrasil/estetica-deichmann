"use client";

import { FormEvent, useState } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import { Alert, Button, ButtonLink, Field, PageHeader, inputClass } from "@/components/ui";

export default function NovoProcedimentoPage() {
  const router = useRouter();
  const [name, setName] = useState("");
  const [category, setCategory] = useState("");
  const [durationMinutes, setDurationMinutes] = useState(60);
  const [basePrice, setBasePrice] = useState("");
  const [active, setActive] = useState(true);
  const [internalNotes, setInternalNotes] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      const created = await api<{ id: string }>("/api/procedures", {
        method: "POST",
        body: JSON.stringify({
          name,
          category: category || null,
          durationMinutes: Number(durationMinutes),
          basePrice: basePrice === "" ? null : Number(basePrice),
          active,
          internalNotes: internalNotes || null,
        }),
      });
      router.push(`/procedimentos/${created.id}/editar`);
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="animate-rise max-w-xl">
      <PageHeader title="Novo procedimento" actions={<ButtonLink href="/procedimentos" variant="ghost">Cancelar</ButtonLink>} />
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
        <Button type="submit" disabled={saving}>{saving ? "Salvando…" : "Salvar"}</Button>
      </form>
    </div>
  );
}
