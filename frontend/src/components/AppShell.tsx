"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { useAuth } from "@/components/AuthProvider";
import { api } from "@/lib/api";
import { mainNav } from "@/lib/nav";

export function AppShell({ children }: { children: React.ReactNode }) {
  const { user, loading, logout } = useAuth();
  const pathname = usePathname();
  const router = useRouter();
  const [failedCount, setFailedCount] = useState(0);
  const isHome = pathname === "/";

  useEffect(() => {
    if (!loading && !user && pathname !== "/login") {
      router.replace("/login");
    }
  }, [loading, user, pathname, router]);

  useEffect(() => {
    if (!user) return;
    api<{ count: number }>("/api/reminders/failed-count")
      .then((r) => setFailedCount(r.count))
      .catch(() => setFailedCount(0));
  }, [user, pathname]);

  if (pathname === "/login") {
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
    <div className="min-h-screen md:grid md:grid-cols-[240px_1fr]">
      <aside className="hidden md:flex flex-col border-r border-[var(--line)] bg-[var(--panel)]/80 backdrop-blur-sm px-5 py-8">
        <Link href="/" className="mb-10 block">
          <p className="font-display text-2xl leading-tight text-[var(--ink)]">
            Estética
            <br />
            Deichmann
          </p>
          <p className="mt-2 text-xs tracking-wide uppercase text-[var(--muted)]">
            Agenda interna
          </p>
        </Link>
        <nav className="flex flex-col gap-1 flex-1">
          <Link
            href="/"
            className={`rounded-md px-3 py-2 text-sm transition ${
              isHome
                ? "bg-[var(--accent-soft)] text-[var(--ink)] font-medium"
                : "text-[var(--muted)] hover:text-[var(--ink)] hover:bg-black/[0.03]"
            }`}
          >
            Início
          </Link>
          {mainNav.map((item) => {
            const active = pathname.startsWith(item.href);
            return (
              <Link
                key={item.href}
                href={item.href}
                className={`rounded-md px-3 py-2 text-sm transition ${
                  active
                    ? "bg-[var(--accent-soft)] text-[var(--ink)] font-medium"
                    : "text-[var(--muted)] hover:text-[var(--ink)] hover:bg-black/[0.03]"
                }`}
              >
                {item.label}
                {item.href === "/lembretes" && failedCount > 0 ? (
                  <span className="ml-2 inline-flex h-5 min-w-5 items-center justify-center rounded-md bg-[var(--danger)] px-1.5 text-[11px] text-white">
                    {failedCount}
                  </span>
                ) : null}
              </Link>
            );
          })}
        </nav>
        <div className="pt-6 border-t border-[var(--line)]">
          <p className="text-sm text-[var(--ink)]">{user.name}</p>
          <button
            type="button"
            onClick={logout}
            className="mt-2 text-sm text-[var(--muted)] hover:text-[var(--ink)]"
          >
            Sair
          </button>
        </div>
      </aside>

      <div className="flex min-h-screen flex-col">
        <header className="md:hidden sticky top-0 z-20 border-b border-[var(--line)] bg-[var(--bg)]/90 backdrop-blur px-4 py-3 flex items-center justify-between">
          <Link href="/" className="font-display text-lg">
            Estética Deichmann
          </Link>
          <button type="button" onClick={logout} className="text-sm text-[var(--muted)]">
            Sair
          </button>
        </header>
        <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-7 md:px-10 md:py-10">
          {children}
        </main>
        <nav className="sticky bottom-0 flex gap-1 overflow-x-auto border-t border-[var(--line)] bg-[var(--panel)]/95 px-2 py-2.5 backdrop-blur md:hidden">
          <Link
            href="/"
            className={`shrink-0 rounded-lg px-3 py-2.5 text-center text-xs ${
              isHome ? "bg-[var(--accent-soft)] font-medium text-[var(--ink)]" : "text-[var(--muted)]"
            }`}
          >
            Início
          </Link>
          {mainNav.map((item) => {
            const active = pathname.startsWith(item.href);
            return (
              <Link
                key={item.href}
                href={item.href}
                className={`shrink-0 rounded-lg px-3 py-2.5 text-center text-xs ${
                  active
                    ? "bg-[var(--accent-soft)] font-medium text-[var(--ink)]"
                    : "text-[var(--muted)]"
                }`}
              >
                {item.label}
                {item.href === "/lembretes" && failedCount > 0 ? ` (${failedCount})` : ""}
              </Link>
            );
          })}
        </nav>
      </div>
    </div>
  );
}
