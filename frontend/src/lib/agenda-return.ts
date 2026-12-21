import { toInputDate } from "@/lib/format";

const LAST_PATH_KEY = "estetica:lastPath";

export type AgendaVista = "dia" | "semana" | "mes";

/** Appointment detail, not the agenda list or the new-appointment form. */
export function isAppointmentDetailPath(pathname: string): boolean {
  return /^\/agenda\/(?!novo$)[^/]+$/.test(pathname);
}

/** Detail plus nested edit / treatment screens for the same appointment. */
export function isAppointmentFlowPath(pathname: string): boolean {
  return /^\/agenda\/(?!novo$)[^/]+(?:\/.*)?$/.test(pathname);
}

export function safeInternalPath(value: string | null | undefined): string | null {
  if (!value) return null;
  if (!value.startsWith("/") || value.startsWith("//")) return null;
  if (value.includes("://") || value.includes("\\")) return null;
  return value;
}

export function agendaHref(vista: AgendaVista, date: Date | string): string {
  const data = typeof date === "string" ? date : toInputDate(date);
  const q = new URLSearchParams();
  q.set("data", data);
  if (vista === "semana" || vista === "mes") q.set("vista", vista);
  return `/agenda?${q.toString()}`;
}

export function appointmentHref(id: string, retorno: string): string {
  const safe = safeInternalPath(retorno) ?? "/agenda";
  return `/agenda/${id}?retorno=${encodeURIComponent(safe)}`;
}

export function withRetorno(path: string, retorno: string | null | undefined): string {
  const safe = safeInternalPath(retorno);
  if (!safe) return path;
  const join = path.includes("?") ? "&" : "?";
  return `${path}${join}retorno=${encodeURIComponent(safe)}`;
}

export function rememberCurrentPath(pathWithSearch: string) {
  if (typeof window === "undefined") return;
  const safe = safeInternalPath(pathWithSearch);
  if (!safe) return;
  sessionStorage.setItem(LAST_PATH_KEY, safe);
}

export function readRememberedPath(): string | null {
  if (typeof window === "undefined") return null;
  return safeInternalPath(sessionStorage.getItem(LAST_PATH_KEY));
}

export function isAgendaPath(path: string): boolean {
  return path === "/agenda" || path.startsWith("/agenda?");
}
