"use client";

import Link from "next/link";
import { FormEvent, useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import { appointmentHref } from "@/lib/agenda-return";
import type { ClientDetail, ClientPackage, PackageTemplate } from "@/lib/types";
import {
  Alert,
  Button,
  ButtonLink,
  EmptyState,
  Field,
  PageHeader,
  SkeletonList,
  StatusPill,
  cardClass,
  inputClass,
} from "@/components/ui";

export default function ClienteDetailPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const [client, setClient] = useState<ClientDetail | null>(null);
  const [templates, setTemplates] = useState<PackageTemplate[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [assigning, setAssigning] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [templateId, setTemplateId] = useState("");
  const [startedAt, setStartedAt] = useState(() => new Date().toISOString().slice(0, 10));

  async function load() {
    const [detail, pkgs] = await Promise.all([
      api<ClientDetail>(`/api/clients/${id}`),
      api<PackageTemplate[]>("/api/packages?active=true"),
    ]);
    setClient(detail);
    setTemplates(pkgs);
    if (!templateId && pkgs.length > 0) setTemplateId(pkgs[0].id);
  }

  useEffect(() => {
    load().catch(() => setError("Não foi possível carregar o cliente"));
  }, [id]); // eslint-disable-line react-hooks/exhaustive-deps

  async function assignPackage(e: FormEvent) {
    e.preventDefault();
    if (!templateId) return;
    setAssigning(true);
    setError(null);
    setInfo(null);
    try {
      await api("/api/client-packages", {
        method: "POST",
        body: JSON.stringify({
          clientId: id,
          packageTemplateId: templateId,
          startedAt,
        }),
      });
      setInfo("Pacote vinculado");
      await load();
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setAssigning(false);
    }
  }

  async function pause(pkg: ClientPackage) {
    setBusyId(pkg.id);
    setError(null);
    setInfo(null);
    try {
      await api(`/api/client-packages/${pkg.id}/pause`, { method: "POST" });
      setInfo("Pacote pausado");
      await load();
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setBusyId(null);
    }
  }

  async function resume(pkg: ClientPackage) {
    setBusyId(pkg.id);
    setError(null);
    setInfo(null);
    try {
      await api(`/api/client-packages/${pkg.id}/resume`, { method: "POST" });
      setInfo("Pacote reativado");
      await load();
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setBusyId(null);
    }
  }

  async function bumpSession(pkg: ClientPackage) {
    if (pkg.sessionsUsed >= pkg.sessionsTotal) return;
    setBusyId(pkg.id);
    setError(null);
    try {
      await api(`/api/client-packages/${pkg.id}`, {
        method: "PUT",
        body: JSON.stringify({ sessionsUsed: pkg.sessionsUsed + 1 }),
      });
      await load();
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setBusyId(null);
    }
  }

  async function deleteClient() {
    if (!client) return;
    const ok = window.confirm(
      `Excluir ${client.name}?\n\nAgendamentos futuros serão cancelados e pacotes ativos serão pausados. O histórico permanece.`,
    );
    if (!ok) return;
    setDeleting(true);
    setError(null);
    try {
      await api(`/api/clients/${id}`, { method: "DELETE" });
      router.push("/clientes");
    } catch (err) {
      setError((err as ApiError).message);
      setDeleting(false);
    }
  }

  if (!client && !error) return <SkeletonList />;
  if (error && !client) return <Alert tone="error">{error}</Alert>;
  if (!client) return <Alert tone="error">Erro</Alert>;

  return (
    <div className="animate-rise">
      <PageHeader
        title={client.name}
        subtitle={[
          client.whatsapp,
          client.email,
          client.birthDate ? `Nasc.: ${client.birthDate.split("-").reverse().join("/")}` : null,
        ]
          .filter(Boolean)
          .join(" · ")}
        actions={
          <>
            <ButtonLink href="/clientes" variant="ghost">← Clientes</ButtonLink>
            <ButtonLink href={`/clientes/${id}/editar`} variant="secondary">Editar</ButtonLink>
            <ButtonLink href={`/agenda/novo?cliente=${id}`}>Agendar</ButtonLink>
            <Button type="button" variant="danger" disabled={deleting} onClick={deleteClient}>
              {deleting ? "Excluindo…" : "Excluir"}
            </Button>
          </>
        }
      />
      {client.notes ? (
        <p className="mb-6 text-sm text-[var(--muted)]">Obs.: {client.notes}</p>
      ) : null}
      {error ? <Alert tone="error">{error}</Alert> : null}
      {info ? <Alert tone="ok">{info}</Alert> : null}

      <h2 className="font-display text-xl mb-3">Pacotes</h2>
      <form onSubmit={assignPackage} className={`${cardClass} mb-4 flex flex-wrap items-end gap-3`}>
        <Field label="Vincular modelo">
          <select
            className={inputClass + " min-w-[220px]"}
            value={templateId}
            onChange={(e) => setTemplateId(e.target.value)}
          >
            {templates.length === 0 ? <option value="">Nenhum modelo ativo</option> : null}
            {templates.map((t) => (
              <option key={t.id} value={t.id}>
                {t.name} ({t.sessionCount} sessões)
              </option>
            ))}
          </select>
        </Field>
        <Field label="Início">
          <input
            className={inputClass + " w-auto"}
            type="date"
            value={startedAt}
            onChange={(e) => setStartedAt(e.target.value)}
          />
        </Field>
        <Button type="submit" disabled={assigning || !templateId}>
          {assigning ? "Vinculando…" : "Vincular"}
        </Button>
      </form>

      {(client.packages || []).length === 0 ? (
        <EmptyState message="Nenhum pacote contratado ainda" />
      ) : (
        <ul className="mb-8 space-y-4">
          {(client.packages || []).map((pkg) => (
            <li key={pkg.id} className={cardClass}>
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex flex-wrap items-center gap-3">
                  <StatusPill status={pkg.status} />
                  <span className="text-base font-semibold md:text-lg">{pkg.packageName}</span>
                </div>
                <span className="text-base text-[var(--muted)]">
                  {pkg.sessionsUsed}/{pkg.sessionsTotal} sessões
                </span>
              </div>
              <p className="mt-2 text-base text-[var(--muted)]">
                Início {pkg.startedAt.split("-").reverse().join("/")}
                {pkg.status === "pausado" && pkg.daysPaused != null
                  ? ` · Pausado há ${pkg.daysPaused} dias`
                  : null}
                {pkg.procedureName ? ` · ${pkg.procedureName}` : null}
              </p>
              <div className="mt-4 flex flex-wrap gap-2.5">
                {pkg.status === "ativo" ? (
                  <>
                    <Button
                      variant="secondary"
                      disabled={busyId === pkg.id}
                      onClick={() => pause(pkg)}
                    >
                      Pausar
                    </Button>
                    <Button
                      variant="ghost"
                      disabled={busyId === pkg.id || pkg.sessionsUsed >= pkg.sessionsTotal}
                      onClick={() => bumpSession(pkg)}
                    >
                      +1 sessão usada
                    </Button>
                  </>
                ) : null}
                {pkg.status === "pausado" ? (
                  <Button disabled={busyId === pkg.id} onClick={() => resume(pkg)}>
                    Retomar
                  </Button>
                ) : null}
              </div>
            </li>
          ))}
        </ul>
      )}

      <h2 className="font-display text-xl mb-3">Histórico</h2>
      {client.history.length === 0 ? (
        <EmptyState
          message="Ainda sem atendimentos"
          action={<ButtonLink href={`/agenda/novo?cliente=${id}`}>Agendar</ButtonLink>}
        />
      ) : (
        <ul className="space-y-4">
          {client.history.map((h) => (
            <li key={h.appointmentId} className={cardClass}>
              <div className="flex flex-wrap items-center justify-between gap-3">
                <Link
                  href={appointmentHref(h.appointmentId, `/clientes/${id}`)}
                  className="text-base font-semibold hover:underline md:text-lg"
                >
                  {h.startAt} · {h.procedureName}
                </Link>
                <StatusPill status={h.status} />
              </div>
              {h.treatmentNotes || h.nextRecommendation ? (
                <p className="mt-2.5 text-base text-[var(--muted)]">
                  Anotações: {h.treatmentNotes || "—"} | Próxima: {h.nextRecommendation || "—"}
                </p>
              ) : null}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
