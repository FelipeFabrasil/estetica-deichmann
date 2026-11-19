"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useParams } from "next/navigation";
import { api } from "@/lib/api";
import type { CampaignDetail } from "@/lib/types";
import {
  Alert,
  ButtonLink,
  EmptyState,
  PageHeader,
  SkeletonList,
  StatusPill,
  cardClass,
} from "@/components/ui";

export default function CampanhaDetailPage() {
  const params = useParams();
  const id = String(params.id);
  const [item, setItem] = useState<CampaignDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setLoading(true);
    api<CampaignDetail>(`/api/campaigns/${id}`)
      .then(setItem)
      .catch(() => setError("Campanha não encontrada"))
      .finally(() => setLoading(false));
  }, [id]);

  if (loading) return <SkeletonList />;
  if (error || !item) {
    return (
      <div className="animate-fade space-y-4">
        <Alert tone="error">{error || "Erro"}</Alert>
        <ButtonLink href="/campanhas" variant="secondary">
          Voltar
        </ButtonLink>
      </div>
    );
  }

  const sent = item.recipients.filter((r) => r.status === "enviado").length;
  const failed = item.recipients.filter((r) => r.status === "falhou").length;

  return (
    <div className="animate-fade">
      <PageHeader
        title={item.title}
        subtitle={
          item.procedureName
            ? `Procedimento: ${item.procedureName}`
            : "Campanha manual"
        }
        actions={<ButtonLink href="/campanhas" variant="secondary">Lista</ButtonLink>}
      />

      <div className={`${cardClass} mb-6 space-y-3`}>
        <p className="text-base whitespace-pre-wrap text-[var(--ink)]">{item.messageBody}</p>
        <div className="flex flex-wrap gap-2 text-sm">
          <StatusPill status={`${sent} enviados`} />
          {failed > 0 ? <StatusPill status={`${failed} falhas`} /> : null}
          <span className="text-[var(--muted)]">{item.recipients.length} destinatárias</span>
        </div>
        <p className="text-sm text-[var(--muted)]">
          Sem Evolution configurada, os envios aparecem como stub (sucesso simulado).
        </p>
      </div>

      {item.recipients.length === 0 ? (
        <EmptyState message="Nenhuma destinatária" />
      ) : (
        <ul className="space-y-3">
          {item.recipients.map((r) => (
            <li key={r.id} className={cardClass}>
              <div className="flex flex-wrap items-center gap-3">
                <StatusPill status={r.status} />
                <Link
                  href={`/clientes/${r.clientId}`}
                  className="text-base font-semibold text-[var(--accent)] underline md:text-lg"
                >
                  {r.clientName}
                </Link>
                <span className="text-base text-[var(--muted)]">{r.clientWhatsapp}</span>
              </div>
              {r.error ? (
                <p className="mt-2 text-sm text-[var(--muted)]">Nota: {r.error}</p>
              ) : null}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
