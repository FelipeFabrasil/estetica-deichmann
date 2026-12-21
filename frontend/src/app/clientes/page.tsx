"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api, ApiError } from "@/lib/api";
import type { Client, ClientImportWhatsAppResult } from "@/lib/types";
import {
  Alert,
  Button,
  ButtonLink,
  EmptyState,
  PageHeader,
  SkeletonList,
  inputClass,
  listPanelClass,
  listRowClass,
} from "@/components/ui";

export default function ClientesPage() {
  const [q, setQ] = useState("");
  const [items, setItems] = useState<Client[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [importing, setImporting] = useState(false);
  const [confirmImport, setConfirmImport] = useState(false);

  async function load(query = q) {
    setLoading(true);
    setError(null);
    try {
      const path = query.trim() ? `/api/clients?q=${encodeURIComponent(query.trim())}` : "/api/clients";
      setItems(await api<Client[]>(path));
    } catch {
      setError("Falha ao buscar clientes");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load("");
  }, []); // eslint-disable-line react-hooks/exhaustive-deps

  async function importFromWhatsApp() {
    setImporting(true);
    setError(null);
    setInfo(null);
    try {
      const result = await api<ClientImportWhatsAppResult>("/api/clients/import-whatsapp", {
        method: "POST",
      });
      setConfirmImport(false);
      setInfo(result.message);
      await load(q);
    } catch (err) {
      setError((err as ApiError).message || "Não foi possível importar os contatos do WhatsApp");
    } finally {
      setImporting(false);
    }
  }

  return (
    <div className="animate-fade">
      <PageHeader
        title="Clientes"
        actions={
          <>
            <Button
              type="button"
              variant="secondary"
              onClick={() => {
                setConfirmImport(true);
                setError(null);
              }}
              disabled={importing}
            >
              Importar do WhatsApp
            </Button>
            <ButtonLink href="/clientes/novo">+ Novo cliente</ButtonLink>
          </>
        }
      />
      {confirmImport ? (
        <div className="mb-4 space-y-3 rounded-xl border border-[var(--line)] bg-[var(--panel)]/70 px-5 py-5">
          <p className="text-base text-[var(--ink)]">
            Importar os contatos do WhatsApp conectado da clínica? Clientes já cadastrados com o
            mesmo telefone são mantidos. O número do Felipe não entra na lista.
          </p>
          <div className="flex flex-wrap gap-2.5">
            <Button type="button" onClick={importFromWhatsApp} disabled={importing}>
              {importing ? "Importando…" : "Confirmar importação"}
            </Button>
            <Button
              type="button"
              variant="ghost"
              onClick={() => setConfirmImport(false)}
              disabled={importing}
            >
              Cancelar
            </Button>
          </div>
        </div>
      ) : null}
      {info ? <div className="mb-4"><Alert tone="ok">{info}</Alert></div> : null}
      <div className="mb-4">
        <input
          className={inputClass}
          placeholder="Buscar por nome ou WhatsApp…"
          value={q}
          onChange={(e) => setQ(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter") load(q);
          }}
        />
      </div>
      {loading ? <SkeletonList /> : null}
      {error ? <Alert tone="error">{error}</Alert> : null}
      {!loading && !error && items.length === 0 ? (
        <EmptyState
          message="Nenhum cliente"
          action={<ButtonLink href="/clientes/novo">Novo cliente</ButtonLink>}
        />
      ) : null}
      {!loading && items.length > 0 ? (
        <ul className={listPanelClass}>
          {items.map((c) => (
            <li key={c.id}>
              <Link href={`/clientes/${c.id}`} className={`${listRowClass} justify-between`}>
                <span className="text-base font-semibold md:text-lg">{c.name}</span>
                <span className="text-base text-[var(--muted)]">{c.whatsapp}</span>
                <span className="w-full text-sm text-[var(--muted)]">
                  último: {c.lastAppointmentLabel || "—"}
                </span>
              </Link>
            </li>
          ))}
        </ul>
      ) : null}
    </div>
  );
}
