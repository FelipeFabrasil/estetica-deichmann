"use client";

import Image from "next/image";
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
  "bg-[var(--cream)]",
  "bg-[var(--accent-soft)]",
  "bg-[var(--mauve-mist)]",
  "bg-[var(--panel)] border border-[var(--line)]",
  "bg-[var(--blush)]/60",
  "bg-[var(--sage-soft)]",
];

export default function HomePage() {
  const { user } = useAuth();
  const welcomeName = firstName(user?.name);
  const [failedCount, setFailedCount] = useState(0);
  const [pausedFollowUpCount, setPausedFollowUpCount] = useState(0);

  useEffect(() => {
    if (!user) return;
    api<{ count: number }>("/api/reminders/failed-count")
      .then((r) => setFailedCount(r.count))
      .catch(() => setFailedCount(0));
    api<{ count: number }>("/api/client-packages/follow-up/count")
      .then((r) => setPausedFollowUpCount(r.count))
      .catch(() => setPausedFollowUpCount(0));
  }, [user]);

  return (
    <div className="agenda-surface animate-fade pb-8">
      <div className="flex items-start gap-4">
        <Image
          src="/identidade-carolina-deichmann.jpg"
          alt=""
          width={64}
          height={64}
          className="mt-1 hidden h-16 w-16 rounded-full object-cover shadow-[0_10px_24px_-14px_rgba(51,51,51,0.35)] sm:block"
        />
        <div>
          <p className="font-brand text-4xl leading-none text-[var(--ink)] md:text-5xl">
            Bem-vinda, {welcomeName}
          </p>
          <p className="mt-3 text-base text-[var(--muted)]">
            Estética Deichmann · escolha por onde começar
          </p>
        </div>
      </div>

      <ul className="mt-8 grid gap-4 sm:grid-cols-2">
        {mainNav.map((item, i) => (
          <li key={item.href}>
            <Link
              href={item.href}
              className={`group flex min-h-[9.5rem] flex-col justify-between rounded-2xl px-6 py-6 transition duration-300 hover:-translate-y-0.5 hover:shadow-[0_16px_36px_-20px_rgba(51,51,51,0.28)] ${cardTones[i % cardTones.length]}`}
            >
              <div>
                <p className="font-display text-2xl text-[var(--ink)] md:text-3xl">
                  {item.label}
                  {item.href === "/lembretes" && failedCount > 0 ? (
                    <span className="ml-2 align-middle text-base font-sans font-medium text-[var(--danger)]">
                      {failedCount}
                    </span>
                  ) : null}
                  {item.href === "/pacotes/pausados" && pausedFollowUpCount > 0 ? (
                    <span className="ml-2 align-middle text-base font-sans font-medium text-[var(--danger)]">
                      {pausedFollowUpCount}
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
