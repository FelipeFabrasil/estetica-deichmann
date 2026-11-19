"use client";

import { FormEvent, useState } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import { Alert, Button, ButtonLink, Field, PageHeader, inputClass } from "@/components/ui";

export default function NovoClientePage() {
  const router = useRouter();
  const [name, setName] = useState("");
  const [whatsapp, setWhatsapp] = useState("");
  const [email, setEmail] = useState("");
  const [birthDate, setBirthDate] = useState("");
  const [notes, setNotes] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      const created = await api<{ id: string }>("/api/clients", {
        method: "POST",
        body: JSON.stringify({
          name,
          whatsapp,
          email: email || null,
          birthDate: birthDate || null,
          notes: notes || null,
        }),
      });
      router.push(`/clientes/${created.id}`);
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="animate-rise max-w-xl">
      <PageHeader title="Novo cliente" actions={<ButtonLink href="/clientes" variant="ghost">Cancelar</ButtonLink>} />
      <form onSubmit={onSubmit} className="space-y-4">
        <Field label="Nome*">
          <input className={inputClass} value={name} onChange={(e) => setName(e.target.value)} required />
        </Field>
        <Field label="WhatsApp*" hint="Obrigatório para lembrete">
          <input className={inputClass} value={whatsapp} onChange={(e) => setWhatsapp(e.target.value)} required />
        </Field>
        <Field label="E-mail">
          <input className={inputClass} type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
        </Field>
        <Field label="Nascimento">
          <input className={inputClass} type="date" value={birthDate} onChange={(e) => setBirthDate(e.target.value)} />
        </Field>
        <Field label="Observações">
          <textarea className={inputClass} rows={3} value={notes} onChange={(e) => setNotes(e.target.value)} />
        </Field>
        {error ? <Alert tone="error">{error}</Alert> : null}
        <Button type="submit" disabled={saving}>{saving ? "Salvando…" : "Salvar"}</Button>
      </form>
    </div>
  );
}
