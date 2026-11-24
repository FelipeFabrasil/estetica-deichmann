"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";

export default function NovoPacoteRedirectPage() {
  const router = useRouter();
  useEffect(() => {
    router.replace("/pacotes/modelos/novo");
  }, [router]);
  return <div className="text-base text-[var(--muted)]">Abrindo novos modelos…</div>;
}
