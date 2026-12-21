"use client";

import { FormEvent, useEffect, useState } from "react";
import { useParams, useRouter, useSearchParams } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import { withRetorno } from "@/lib/agenda-return";
import type { Appointment } from "@/lib/types";
import { formatDateShort, formatTime, parseLocal } from "@/lib/format";
import { Alert, Button, ButtonLink, Field, PageHeader, SkeletonList, inputClass } from "@/components/ui";

export default function AtendimentoPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const search = useSearchParams();
  const retorno = search.get("retorno");
  const detailHref = withRetorno(`/agenda/${id}`, retorno);
  const [item, setItem] = useState<Appointment | null>(null);
  const [notes, setNotes] = useState("");
  const [next, setNext] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    api<Appointment>(`/api/appointments/${id}`)
      .then((a) => {
        setItem(a);
        setNotes(a.treatmentNotes || "");
        setNext(a.nextRecommendation || "");
      })
      .catch(() => setError("Não foi possível carregar"));
  }, [id]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      await api(`/api/appointments/${id}/complete`, {
        method: "POST",
        body: JSON.stringify({ treatmentNotes: notes, nextRecommendation: next }),
      });
      router.push(detailHref);
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setSaving(false);
    }
  }

  if (!item && !error) return <SkeletonList />;
  if (!item) return <Alert tone="error">{error}</Alert>;

  const start = parseLocal(item.startAt);

  return (
    <div className="animate-rise max-w-xl">
      <PageHeader
        title={`Registrar atendimento — ${item.clientName}`}
        subtitle={`${item.procedureName} · ${formatDateShort(start)} ${formatTime(start)}`}
        actions={<ButtonLink href={detailHref} variant="ghost">← Detalhe</ButtonLink>}
      />
      <form onSubmit={onSubmit} className="space-y-4">
        <Field label="Anotações">
          <textarea className={inputClass} rows={5} value={notes} onChange={(e) => setNotes(e.target.value)} />
        </Field>
        <Field label="Próxima recomendação">
          <textarea className={inputClass} rows={3} value={next} onChange={(e) => setNext(e.target.value)} />
        </Field>
        {error ? <Alert tone="error">{error}</Alert> : null}
        <div className="flex gap-2">
          <ButtonLink href={detailHref} variant="secondary">Cancelar</ButtonLink>
          <Button type="submit" disabled={saving}>
            {saving ? "Salvando…" : "Salvar e concluir"}
          </Button>
        </div>
      </form>
    </div>
  );
}
