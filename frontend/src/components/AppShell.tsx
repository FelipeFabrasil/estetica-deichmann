"use client";

import Image from "next/image";
import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { useEffect, useState } from "react";
import { useAuth } from "@/components/AuthProvider";
import { NotificationBell } from "@/components/NotificationBell";
import {
  isAppointmentDetailPath,
  isAppointmentFlowPath,
  readRememberedPath,
  rememberCurrentPath,
  safeInternalPath,
} from "@/lib/agenda-return";

export function AppShell({ children }: { children: React.ReactNode }) {
  const { user, loading, logout } = useAuth();
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const router = useRouter();
  const isHome = pathname === "/";
  const isLogin = pathname === "/login";
  const search = searchParams.toString();
  const retornoParam = searchParams.get("retorno");
  const [sessionBack, setSessionBack] = useState<string | null>(null);

  useEffect(() => {
    if (!loading && !user && !isLogin) {
      router.replace("/login");
    }
  }, [loading, user, isLogin, router]);

  useEffect(() => {
    if (isAppointmentFlowPath(pathname)) {
      setSessionBack(readRememberedPath());
      return;
    }
    const path = search ? `${pathname}?${search}` : pathname;
    rememberCurrentPath(path);
    setSessionBack(null);
  }, [pathname, search]);

  const voltarHref = isAppointmentDetailPath(pathname)
    ? safeInternalPath(retornoParam) || sessionBack || "/agenda"
    : "/";

  if (isLogin) {
    return <>{children}</>;
  }

  if (loading || !user) {
    return (
      <div className="min-h-screen grid place-items-center text-[var(--muted)]">
        Carregando…
      </div>
    );
  }

  return (
    <div className="flex min-h-screen flex-col">
      <header className="sticky top-0 z-20 border-b border-[var(--line)] bg-[color-mix(in_srgb,var(--bg)_92%,transparent)] backdrop-blur px-4 py-3 md:px-8">
        <div className="mx-auto flex w-full max-w-5xl items-center justify-between gap-3">
          <Link
            href="/"
            className="flex min-w-0 items-center gap-2.5 rounded-full focus:outline-none focus-visible:ring-2 focus-visible:ring-[var(--accent)]"
          >
            <Image
              src="/identidade-carolina-deichmann.jpg"
              alt="Carolina Deichmann"
              width={40}
              height={40}
              className="h-10 w-10 shrink-0 rounded-full object-cover shadow-[0_8px_18px_-12px_rgba(51,51,51,0.45)]"
              priority
            />
            <span className="font-brand min-w-0 truncate py-0.5 text-xl leading-snug text-[var(--ink)] md:text-2xl">
              Carolina Deichmann
            </span>
          </Link>
          <div className="flex shrink-0 items-center gap-2 sm:gap-3">
            <NotificationBell />
            <span className="hidden text-sm text-[var(--muted)] sm:inline">{user.name}</span>
            <button
              type="button"
              onClick={logout}
              className="text-sm text-[var(--muted)] hover:text-[var(--ink)]"
            >
              Sair
            </button>
          </div>
        </div>
      </header>

      <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-7 md:px-10 md:py-10">
        {!isHome ? (
          <div className="mb-5">
            <Link
              href={voltarHref}
              className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--line)] bg-[var(--panel)]/90 px-4 py-2.5 text-base font-medium text-[var(--ink)] shadow-[0_8px_20px_-16px_rgba(51,51,51,0.35)] transition hover:border-[var(--accent)] hover:text-[var(--accent)]"
            >
              <span aria-hidden>←</span>
              Voltar
            </Link>
          </div>
        ) : null}
        {children}
      </main>
    </div>
  );
}
