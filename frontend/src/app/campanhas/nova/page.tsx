"use client";

import { useEffect, useMemo, useState } from "react";
import { useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { CampaignDetail, Client, Procedure } from "@/lib/types";
import {
  Alert,
  Button,
  Field,
  PageHeader,
  cardClass,
  inputClass,
} from "@/components/ui";

export default function NovaCampanhaPage() {
  const router = useRouter();
  const [title, setTitle] = useState("");
  const [messageBody, setMessageBody] = useState(
    "Olá {nome}! A Carol da Estética Deichmann preparou uma novidade para você: {procedimento}. Quer agendar? Responda esta mensagem.",
  );
  const [procedureId, setProcedureId] = useState("");
  const [allClients, setAllClients] = useState(true);
  const [selected, setSelected] = useState<Record<string, boolean>>({});
  const [clients, setClients] = useState<Client[]>([]);
  const [procedures, setProcedures] = useState<Procedure[]>([]);
  const [filter, setFilter] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    Promise.all([
      api<Client[]>("/api/clients"),
      api<Procedure[]>("/api/procedures?active=true"),
    ])
      .then(([c, p]) => {
        setClients(c);
        setProcedures(p);
      })
      .catch(() => setError("Falha ao carregar clientes/procedimentos"));
  }, []);

  const filtered = useMemo(() => {
    const q = filter.trim().toLowerCase();
    if (!q) return clients;
    return clients.filter(
      (c) => c.name.toLowerCase().includes(q) || c.whatsapp.includes(q),
    );
  }, [clients, filter]);

  const selectedCount = Object.values(selected).filter(Boolean).length;

  async function submit(e: React.FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const clientIds = allClients
        ? []
        : Object.entries(selected)
            .filter(([, on]) => on)
            .map(([id]) => id);
      if (!allClients && clientIds.length === 0) {
        throw { message: "Selecione ao menos uma cliente" } satisfies ApiError;
      }
      const created = await api<CampaignDetail>("/api/campaigns", {
        method: "POST",
        body: JSON.stringify({
          title: title.trim(),
          messageBody: messageBody.trim(),
          procedureId: procedureId || null,
          allClients,
          clientIds,
        }),
      });
      router.replace(`/campanhas/${created.id}`);
    } catch (err) {
      setError((err as ApiError).message);
      setBusy(false);
    }
  }

  return (
    <div className="animate-fade">
      <PageHeader title="Nova campanha" subtitle="Escreva, escolha o público e envie pelo WhatsApp" />
      <form onSubmit={submit} className={`${cardClass} space-y-5`}>
        {error ? <Alert tone="error">{error}</Alert> : null}
        <Field label="Título interno">
          <input
            className={inputClass}
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            required
            placeholder="Ex.: Oferta limpeza de pele março"
          />
        </Field>
        <Field
          label="Mensagem"
          hint="Placeholders: {nome} e {procedimento} (se escolher um procedimento abaixo)."
        >
          <textarea
            className={inputClass + " min-h-[140px]"}
            value={messageBody}
            onChange={(e) => setMessageBody(e.target.value)}
            required
          />
        </Field>
        <Field label="Procedimento (opcional)">
          <select
            className={inputClass}
            value={procedureId}
            onChange={(e) => setProcedureId(e.target.value)}
          >
            <option value="">Sem procedimento</option>
            {procedures.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name}
              </option>
            ))}
          </select>
        </Field>

        <div className="space-y-3">
          <p className="text-base text-[var(--ink)]">Destinatárias</p>
          <label className="flex items-center gap-2 text-base">
            <input
              type="radio"
              checked={allClients}
              onChange={() => setAllClients(true)}
            />
            Todas as clientes ({clients.length})
          </label>
          <label className="flex items-center gap-2 text-base">
            <input
              type="radio"
              checked={!allClients}
              onChange={() => setAllClients(false)}
            />
            Selecionar clientes
            {!allClients ? ` (${selectedCount})` : ""}
          </label>
        </div>

        {!allClients ? (
          <div className="space-y-3">
            <input
              className={inputClass}
              placeholder="Filtrar por nome ou WhatsApp…"
              value={filter}
              onChange={(e) => setFilter(e.target.value)}
            />
            <ul className="max-h-72 overflow-y-auto rounded-lg border border-[var(--line)] divide-y divide-[var(--line)]">
              {filtered.map((c) => (
                <li key={c.id}>
                  <label className="flex cursor-pointer items-center gap-3 px-4 py-3 text-base hover:bg-black/[0.02]">
                    <input
                      type="checkbox"
                      checked={!!selected[c.id]}
                      onChange={(e) =>
                        setSelected((prev) => ({ ...prev, [c.id]: e.target.checked }))
                      }
                    />
                    <span className="font-medium">{c.name}</span>
                    <span className="text-[var(--muted)]">{c.whatsapp}</span>
                  </label>
                </li>
              ))}
              {filtered.length === 0 ? (
                <li className="px-4 py-6 text-center text-[var(--muted)]">Nenhuma cliente</li>
              ) : null}
            </ul>
          </div>
        ) : null}

        <div className="flex flex-wrap gap-2.5 pt-2">
          <Button type="submit" disabled={busy}>
            {busy ? "Enviando…" : "Enviar campanha"}
          </Button>
          <Button type="button" variant="ghost" onClick={() => router.back()} disabled={busy}>
            Cancelar
          </Button>
        </div>
      </form>
    </div>
  );
}
