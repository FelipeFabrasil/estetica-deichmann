"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useParams } from "next/navigation";
import { api } from "@/lib/api";
import type { ClientDetail } from "@/lib/types";
import {
  Alert,
  ButtonLink,
  EmptyState,
  PageHeader,
  SkeletonList,
  StatusPill,
} from "@/components/ui";

export default function ClienteDetailPage() {
  const { id } = useParams<{ id: string }>();
  const [client, setClient] = useState<ClientDetail | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api<ClientDetail>(`/api/clients/${id}`)
      .then(setClient)
      .catch(() => setError("Não foi possível carregar o cliente"));
  }, [id]);

  if (!client && !error) return <SkeletonList />;
  if (error || !client) return <Alert tone="error">{error || "Erro"}</Alert>;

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
          </>
        }
      />
      {client.notes ? (
        <p className="mb-6 text-sm text-[var(--muted)]">Obs.: {client.notes}</p>
      ) : null}

      <h2 className="font-display text-xl mb-3">Histórico</h2>
      {client.history.length === 0 ? (
        <EmptyState
          message="Ainda sem atendimentos"
          action={<ButtonLink href={`/agenda/novo?cliente=${id}`}>Agendar</ButtonLink>}
        />
      ) : (
        <ul className="space-y-3">
          {client.history.map((h) => (
            <li
              key={h.appointmentId}
              className="rounded-lg border border-[var(--line)] bg-[var(--panel)]/70 px-4 py-3"
            >
              <div className="flex flex-wrap items-center gap-2 justify-between">
                <Link href={`/agenda/${h.appointmentId}`} className="font-medium hover:underline">
                  {h.startAt} · {h.procedureName}
                </Link>
                <StatusPill status={h.status} />
              </div>
              {h.treatmentNotes || h.nextRecommendation ? (
                <p className="mt-2 text-sm text-[var(--muted)]">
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
