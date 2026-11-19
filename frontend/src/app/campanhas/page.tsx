"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { api } from "@/lib/api";
import type { CampaignSummary } from "@/lib/types";
import {
  Alert,
  ButtonLink,
  EmptyState,
  PageHeader,
  SkeletonList,
  StatusPill,
  cardClass,
} from "@/components/ui";

export default function CampanhasPage() {
  const [items, setItems] = useState<CampaignSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setLoading(true);
    api<CampaignSummary[]>("/api/campaigns")
      .then(setItems)
      .catch(() => setError("Falha ao carregar campanhas"))
      .finally(() => setLoading(false));
  }, []);

  return (
    <div className="animate-fade">
      <PageHeader
        title="Campanhas"
        subtitle="Ofertas e mensagens manuais via WhatsApp"
        actions={<ButtonLink href="/campanhas/nova">+ Nova campanha</ButtonLink>}
      />
      {loading ? <SkeletonList /> : null}
      {error ? <Alert tone="error">{error}</Alert> : null}
      {!loading && !error && items.length === 0 ? (
        <EmptyState
          message="Nenhuma campanha ainda"
          action={<ButtonLink href="/campanhas/nova">Criar campanha</ButtonLink>}
        />
      ) : null}
      {!loading && items.length > 0 ? (
        <ul className="space-y-4">
          {items.map((c) => (
            <li key={c.id}>
              <Link href={`/campanhas/${c.id}`} className={`${cardClass} block hover:bg-black/[0.02]`}>
                <div className="flex flex-wrap items-center gap-3">
                  <span className="text-base font-semibold md:text-lg">{c.title}</span>
                  {c.procedureName ? (
                    <span className="text-sm text-[var(--muted)]">· {c.procedureName}</span>
                  ) : null}
                </div>
                <p className="mt-2 line-clamp-2 text-base text-[var(--muted)]">{c.messageBody}</p>
                <div className="mt-3 flex flex-wrap gap-2 text-sm">
                  <StatusPill status={`${c.sentCount} enviados`} />
                  {c.failedCount > 0 ? <StatusPill status={`${c.failedCount} falhas`} /> : null}
                  <span className="text-[var(--muted)]">{c.totalRecipients} destinatárias</span>
                </div>
              </Link>
            </li>
          ))}
        </ul>
      ) : null}
    </div>
  );
}
