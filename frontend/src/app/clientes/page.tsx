"use client";

import Link from "next/link";
import { useEffect, useMemo, useState } from "react";
import { api, ApiError } from "@/lib/api";
import type {
  Client,
  ClientImportWhatsAppResult,
  WhatsAppImportContact,
  WhatsAppImportPreview,
} from "@/lib/types";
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

function formatPhone(phone: string): string {
  const digits = phone.replace(/\D/g, "");
  if (digits.length === 13 && digits.startsWith("55")) {
    return `+${digits.slice(0, 2)} (${digits.slice(2, 4)}) ${digits.slice(4, 9)}-${digits.slice(9)}`;
  }
  if (digits.length === 12 && digits.startsWith("55")) {
    return `+${digits.slice(0, 2)} (${digits.slice(2, 4)}) ${digits.slice(4, 8)}-${digits.slice(8)}`;
  }
  return phone;
}

export default function ClientesPage() {
  const [q, setQ] = useState("");
  const [items, setItems] = useState<Client[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [importOpen, setImportOpen] = useState(false);
  const [loadingContacts, setLoadingContacts] = useState(false);
  const [importing, setImporting] = useState(false);
  const [contacts, setContacts] = useState<WhatsAppImportContact[]>([]);
  const [selected, setSelected] = useState<Record<string, boolean>>({});
  const [contactQuery, setContactQuery] = useState("");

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

  const filteredContacts = useMemo(() => {
    const query = contactQuery.trim().toLowerCase();
    const digits = contactQuery.replace(/\D/g, "");
    if (!query) return contacts;
    return contacts.filter((contact) => {
      const nameMatch = contact.name.toLowerCase().includes(query);
      const phoneMatch =
        contact.phone.includes(query) ||
        (digits.length > 0 && contact.phone.includes(digits)) ||
        formatPhone(contact.phone).toLowerCase().includes(query);
      return nameMatch || phoneMatch;
    });
  }, [contacts, contactQuery]);

  const selectedPhones = useMemo(
    () => contacts.filter((contact) => selected[contact.phone]).map((contact) => contact.phone),
    [contacts, selected],
  );

  function closeImport() {
    setImportOpen(false);
    setContacts([]);
    setSelected({});
    setContactQuery("");
    setLoadingContacts(false);
  }

  async function openImport() {
    setImportOpen(true);
    setError(null);
    setInfo(null);
    setSelected({});
    setContactQuery("");
    setContacts([]);
    setLoadingContacts(true);
    try {
      const preview = await api<WhatsAppImportPreview>("/api/clients/import-whatsapp");
      setContacts(preview.contacts);
    } catch (err) {
      setImportOpen(false);
      setError((err as ApiError).message || "Não foi possível carregar os contatos do WhatsApp");
    } finally {
      setLoadingContacts(false);
    }
  }

  async function importFromWhatsApp() {
    if (selectedPhones.length === 0) {
      setError("Selecione ao menos um contato para importar.");
      return;
    }
    setImporting(true);
    setError(null);
    setInfo(null);
    try {
      const result = await api<ClientImportWhatsAppResult>("/api/clients/import-whatsapp", {
        method: "POST",
        body: JSON.stringify({ phones: selectedPhones }),
      });
      closeImport();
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
              onClick={openImport}
              disabled={importing || loadingContacts}
            >
              Importar do WhatsApp
            </Button>
            <ButtonLink href="/clientes/novo">+ Novo cliente</ButtonLink>
          </>
        }
      />
      {importOpen ? (
        <div className="mb-4 space-y-3 rounded-xl border border-[var(--line)] bg-[var(--panel)]/70 px-5 py-5">
          <p className="text-base text-[var(--ink)]">
            Selecione os contatos do WhatsApp conectado da clínica para importar. Nenhum contato
            começa marcado.
          </p>
          {loadingContacts ? (
            <p className="text-base text-[var(--muted)]">Carregando contatos…</p>
          ) : (
            <>
              <input
                className={inputClass}
                placeholder="Buscar contato por nome ou telefone…"
                value={contactQuery}
                onChange={(e) => setContactQuery(e.target.value)}
              />
              {contacts.length === 0 ? (
                <p className="text-base text-[var(--muted)]">Nenhum contato novo para importar.</p>
              ) : (
                <ul className="max-h-80 overflow-y-auto rounded-lg border border-[var(--line)] divide-y divide-[var(--line)] bg-white">
                  {filteredContacts.map((contact) => (
                    <li key={contact.phone}>
                      <label className="flex cursor-pointer items-start gap-3 px-4 py-3 text-base hover:bg-black/[0.02] sm:items-center">
                        <input
                          type="checkbox"
                          className="mt-1 h-4 w-4 shrink-0 accent-[var(--accent)] sm:mt-0"
                          checked={!!selected[contact.phone]}
                          onChange={(e) =>
                            setSelected((prev) => ({ ...prev, [contact.phone]: e.target.checked }))
                          }
                          disabled={importing}
                        />
                        <span className="flex min-w-0 flex-1 flex-col gap-0.5 sm:flex-row sm:items-center sm:justify-between sm:gap-3">
                          <span className="font-medium">{contact.name}</span>
                          <span className="text-[var(--muted)]">{formatPhone(contact.phone)}</span>
                        </span>
                      </label>
                    </li>
                  ))}
                  {filteredContacts.length === 0 ? (
                    <li className="px-4 py-6 text-center text-[var(--muted)]">
                      Nenhum contato corresponde à busca.
                    </li>
                  ) : null}
                </ul>
              )}
              <p className="text-sm text-[var(--muted)]">
                {selectedPhones.length === 0
                  ? "Nenhum contato selecionado"
                  : `${selectedPhones.length} contato(s) selecionado(s)`}
              </p>
            </>
          )}
          <div className="flex flex-wrap gap-2.5">
            <Button
              type="button"
              onClick={importFromWhatsApp}
              disabled={importing || loadingContacts || selectedPhones.length === 0}
            >
              {importing ? "Importando…" : "Importar selecionados"}
            </Button>
            <Button type="button" variant="ghost" onClick={closeImport} disabled={importing}>
              Cancelar
            </Button>
          </div>
        </div>
      ) : null}
      {info ? (
        <div className="mb-4">
          <Alert tone="ok">{info}</Alert>
        </div>
      ) : null}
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
