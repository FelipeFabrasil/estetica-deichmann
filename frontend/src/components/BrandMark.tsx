import Image from "next/image";
import Link from "next/link";

type BrandMarkProps = {
  /** Pass null to render without a link (e.g. login hero). */
  href?: string | null;
  size?: "login" | "sidebar" | "header" | "home";
  showTagline?: boolean;
  className?: string;
};

const sizes = {
  login: { width: 280, height: 280, className: "h-auto w-[min(280px,72vw)]" },
  sidebar: { width: 160, height: 160, className: "h-auto w-[148px]" },
  header: { width: 40, height: 40, className: "h-10 w-10" },
  home: { width: 72, height: 72, className: "h-[72px] w-[72px]" },
};

export function BrandMark({
  href,
  size = "sidebar",
  showTagline = false,
  className = "",
}: BrandMarkProps) {
  const dims = sizes[size];
  const img = (
    <Image
      src="/identidade-carolina-deichmann.jpg"
      alt="Carolina Deichmann · Estética Deichmann"
      width={dims.width}
      height={dims.height}
      className={`${dims.className} rounded-full object-cover shadow-[0_12px_32px_-16px_rgba(51,51,51,0.35)]`}
      priority={size === "login"}
    />
  );

  const content = (
    <span className={`inline-flex flex-col items-center gap-2 ${className}`}>
      {img}
      {showTagline ? (
        <span className="text-center">
          <span className="block text-[11px] font-medium uppercase tracking-[0.22em] text-[var(--ink)]">
            Esteta Cosmetóloga
          </span>
          <span className="mt-1 block text-sm text-[var(--muted)]">
            · @esteticadeichmann ·
          </span>
        </span>
      ) : null}
    </span>
  );

  if (href === null) return content;
  return (
    <Link
      href={href ?? "/"}
      className="inline-flex rounded-full focus:outline-none focus-visible:ring-2 focus-visible:ring-[var(--accent)]"
    >
      {content}
    </Link>
  );
}

/** Script wordmark when the circular logo is too large */
export function BrandWordmark({
  href = "/",
  className = "",
  compact = false,
}: {
  href?: string;
  className?: string;
  compact?: boolean;
}) {
  const inner = (
    <span className={`block leading-none ${className}`}>
      <span className={`font-brand text-[var(--ink)] ${compact ? "text-2xl" : "text-3xl"}`}>
        Carolina Deichmann
      </span>
      {!compact ? (
        <span className="mt-1.5 block text-[10px] font-medium uppercase tracking-[0.2em] text-[var(--muted)]">
          Estética Deichmann
        </span>
      ) : null}
    </span>
  );
  return (
    <Link href={href} className="block focus:outline-none focus-visible:ring-2 focus-visible:ring-[var(--accent)] rounded-sm">
      {inner}
    </Link>
  );
}
