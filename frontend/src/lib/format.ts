const weekdays = [
  "domingo",
  "segunda",
  "terça",
  "quarta",
  "quinta",
  "sexta",
  "sábado",
];

const monthsShort = [
  "jan",
  "fev",
  "mar",
  "abr",
  "mai",
  "jun",
  "jul",
  "ago",
  "set",
  "out",
  "nov",
  "dez",
];

const monthsLong = [
  "janeiro",
  "fevereiro",
  "março",
  "abril",
  "maio",
  "junho",
  "julho",
  "agosto",
  "setembro",
  "outubro",
  "novembro",
  "dezembro",
];

const weekdaysShort = ["DOM", "SEG", "TER", "QUA", "QUI", "SEX", "SÁB"];

export function parseLocal(iso: string): Date {
  // Backend sends LocalDateTime without Z — treat as local
  if (iso.endsWith("Z") || /[+-]\d{2}:\d{2}$/.test(iso)) {
    return new Date(iso);
  }
  return new Date(iso.replace(" ", "T"));
}

export function toInputDate(d: Date): string {
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

export function toInputTime(d: Date): string {
  return `${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
}

export function formatDayHeading(d: Date): string {
  const wd = weekdays[d.getDay()];
  const label = wd.charAt(0).toUpperCase() + wd.slice(1, 3);
  return `${label}, ${d.getDate()} ${monthsShort[d.getMonth()]} ${d.getFullYear()}`;
}

export function formatMonthYearUpper(d: Date): string {
  return `${monthsLong[d.getMonth()].toUpperCase()} ${d.getFullYear()}`;
}

export function weekdayShort(d: Date): string {
  return weekdaysShort[d.getDay()];
}

export function isSameDay(a: Date, b: Date): boolean {
  return toInputDate(a) === toInputDate(b);
}

/** Inclusive start / exclusive end of the local calendar day. */
export function dayBounds(d: Date): { start: Date; end: Date } {
  const start = new Date(d);
  start.setHours(0, 0, 0, 0);
  return { start, end: addDays(start, 1) };
}

/** True when [rangeStart, rangeEnd) overlaps the calendar day of `day`. */
export function overlapsDay(rangeStart: Date, rangeEnd: Date, day: Date): boolean {
  const { start, end } = dayBounds(day);
  return rangeStart < end && rangeEnd > start;
}

export function formatDateLong(d: Date): string {
  const wd = weekdays[d.getDay()];
  return `${wd}, ${d.getDate()} de ${monthsLong[d.getMonth()]} de ${d.getFullYear()}`;
}

export function formatDateShort(d: Date): string {
  return `${String(d.getDate()).padStart(2, "0")}/${String(d.getMonth() + 1).padStart(2, "0")}/${d.getFullYear()}`;
}

export function formatTime(d: Date): string {
  return toInputTime(d);
}

export function formatMoney(value?: number | null): string {
  if (value == null) return "—";
  return value.toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
}

export function startOfWeek(d: Date): Date {
  const result = new Date(d);
  const day = result.getDay();
  const diff = day === 0 ? -6 : 1 - day;
  result.setDate(result.getDate() + diff);
  result.setHours(0, 0, 0, 0);
  return result;
}

export function addDays(d: Date, n: number): Date {
  const result = new Date(d);
  result.setDate(result.getDate() + n);
  return result;
}

export function addMonths(d: Date, n: number): Date {
  const result = new Date(d.getFullYear(), d.getMonth() + n, 1);
  const lastDay = new Date(result.getFullYear(), result.getMonth() + 1, 0).getDate();
  result.setDate(Math.min(d.getDate(), lastDay));
  result.setHours(d.getHours(), d.getMinutes(), d.getSeconds(), d.getMilliseconds());
  return result;
}

/** Monday-first calendar cells covering the month, including adjacent days. */
export function monthGrid(d: Date): Date[] {
  const year = d.getFullYear();
  const month = d.getMonth();
  const first = new Date(year, month, 1);
  const startPad = (first.getDay() + 6) % 7;
  const daysInMonth = new Date(year, month + 1, 0).getDate();
  const cells: Date[] = [];
  for (let i = 0; i < startPad; i++) {
    cells.push(addDays(first, i - startPad));
  }
  for (let day = 1; day <= daysInMonth; day++) {
    cells.push(new Date(year, month, day));
  }
  while (cells.length % 7 !== 0) {
    cells.push(addDays(cells[cells.length - 1], 1));
  }
  return cells;
}

export function isSameMonth(a: Date, b: Date): boolean {
  return a.getFullYear() === b.getFullYear() && a.getMonth() === b.getMonth();
}

export function statusLabel(status: string): string {
  const map: Record<string, string> = {
    agendado: "agendado",
    confirmado: "confirmado",
    concluido: "concluído",
    cancelado: "cancelado",
    "no-show": "no-show",
    pendente: "pendente",
    enviado: "enviado",
    falhou: "falhou",
    "n/a": "n/a",
  };
  return map[status] || status;
}

export const DAY_NAMES = [
  "",
  "Segunda",
  "Terça",
  "Quarta",
  "Quinta",
  "Sexta",
  "Sábado",
  "Domingo",
];
