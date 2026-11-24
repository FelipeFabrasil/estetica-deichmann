"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";

/** Legacy route — follow-up lives under Pacotes → Pausado. */
export default function PacotesPausadosRedirectPage() {
  const router = useRouter();
  useEffect(() => {
    router.replace("/pacotes?tab=pausado");
  }, [router]);
  return (
    <div className="text-base text-[var(--muted)]">Abrindo pacotes pausados…</div>
  );
}
