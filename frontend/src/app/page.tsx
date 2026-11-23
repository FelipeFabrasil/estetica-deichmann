"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { useAuth } from "@/components/AuthProvider";
import { api } from "@/lib/api";
import { mainNav } from "@/lib/nav";

function firstName(fullName?: string | null): string {
  if (!fullName?.trim()) return "Carol";
  return fullName.trim().split(/\s+/)[0];
}

const cardTones = [
  "bg-[var(--sage-soft)]",
  "bg-[var(--accent-soft)]",
  "bg-[var(--cream)]",
  "bg-[var(--panel)] border border-[var(--line)]",
  "bg-[var(--blush)]/55",
  "bg-[var(--sage-soft)]",
];

export default function HomePage() {
  const { user } = useAuth();
  const welcomeName = firstName(user?.name);
  const [failedCount, setFailedCount] = useState(0);

  useEffect(() => {
    if (!user) return;
    api<{ count: number }>("/api/reminders/failed-count")
      .then((r) => setFailedCount(r.count))
      .catch(() => setFailedCount(0));
  }, [user]);

  return (
    <div className="agenda-surface animate-fade pb-8">
      <p className="font-display text-3xl text-[var(--ink)] md:text-4xl">
        Bem-vinda, {welcomeName}
      </p>
      <p className="mt-2 text-base text-[var(--muted)]">
        Estética Deichmann · escolha por onde começar
      </p>

      <ul className="mt-8 grid gap-4 sm:grid-cols-2">
        {mainNav.map((item, i) => (
          <li key={item.href}>
            <Link
              href={item.href}
              className={`group flex min-h-[9.5rem] flex-col justify-between rounded-2xl px-6 py-6 transition duration-300 hover:-translate-y-0.5 hover:shadow-[0_16px_36px_-20px_rgba(42,47,44,0.35)] ${cardTones[i % cardTones.length]}`}
            >
              <div>
                <p className="font-display text-2xl text-[var(--ink)] md:text-3xl">
                  {item.label}
                  {item.href === "/lembretes" && failedCount > 0 ? (
                    <span className="ml-2 align-middle text-base font-sans font-medium text-[var(--danger)]">
                      {failedCount}
                    </span>
                  ) : null}
                </p>
                <p className="mt-2 text-base text-[var(--ink)]/80">{item.description}</p>
              </div>
              <span className="mt-4 text-sm font-medium text-[var(--accent)] transition group-hover:translate-x-0.5">
                Abrir →
              </span>
            </Link>
          </li>
        ))}
      </ul>
    </div>
  );
}
