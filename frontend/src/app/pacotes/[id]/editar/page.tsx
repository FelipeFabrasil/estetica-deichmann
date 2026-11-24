"use client";

import { useEffect } from "react";
import { useParams, useRouter } from "next/navigation";

export default function EditarPacoteRedirectPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  useEffect(() => {
    router.replace(`/pacotes/modelos/${id}/editar`);
  }, [id, router]);
  return <div className="text-base text-[var(--muted)]">Abrindo modelo…</div>;
}
