"use client";

import { FormEvent, useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import { api, ApiError } from "@/lib/api";
import type { Professional, WorkHours } from "@/lib/types";
import { DAY_NAMES, formatDateShort, formatTime, parseLocal } from "@/lib/format";
import {
  Alert,
  Button,
  ButtonLink,
  Field,
  PageHeader,
  SkeletonList,
  inputClass,
} from "@/components/ui";

const DEFAULT_HOURS: WorkHours[] = [1, 2, 3, 4, 5, 6, 7].map((day) => ({
  dayOfWeek: day,
  startTime: "09:00",
  endTime: "18:00",
  active: day <= 5,
}));

export default function EditarProfissionalPage() {
  const { id } = useParams<{ id: string }>();
  const router = useRouter();
  const [loading, setLoading] = useState(true);
  const [name, setName] = useState("");
  const [active, setActive] = useState(true);
  const [workHours, setWorkHours] = useState<WorkHours[]>(DEFAULT_HOURS);
  const [blocks, setBlocks] = useState<Professional["blocks"]>([]);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const [blockStart, setBlockStart] = useState("");
  const [blockEnd, setBlockEnd] = useState("");
  const [blockReason, setBlockReason] = useState("Almoço");

  async function load() {
    setLoading(true);
    try {
      const p = await api<Professional>(`/api/professionals/${id}`);
      setName(p.name);
      setActive(p.active);
      const merged = DEFAULT_HOURS.map((d) => {
        const found = p.workHours.find((h) => h.dayOfWeek === d.dayOfWeek);
        if (!found) return d;
        return {
          ...found,
          startTime: found.startTime.slice(0, 5),
          endTime: found.endTime.slice(0, 5),
        };
      });
      setWorkHours(merged);
      setBlocks(p.blocks);
    } catch {
      setError("Não foi possível carregar o profissional");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
  }, [id]); // eslint-disable-line react-hooks/exhaustive-deps

  async function onSave(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError(null);
    setNotice(null);
    try {
      const updated = await api<Professional>(`/api/professionals/${id}`, {
        method: "PUT",
        body: JSON.stringify({ name, active, workHours }),
      });
      setActive(updated.active);
      setBlocks(updated.blocks);
      setNotice("Salvo");
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setSaving(false);
    }
  }

  async function deactivate() {
    setSaving(true);
    setError(null);
    try {
      const updated = await api<Professional>(`/api/professionals/${id}/deactivate`, {
        method: "POST",
      });
      setActive(updated.active);
      setNotice("Profissional inativado");
    } catch (err) {
      setError((err as ApiError).message);
    } finally {
      setSaving(false);
    }
  }

  async function addBlock() {
    setError(null);
    try {
      const updated = await api<Professional>(`/api/professionals/${id}/blocks`, {
        method: "POST",
        body: JSON.stringify({
          startAt: blockStart.length === 16 ? `${blockStart}:00` : blockStart,
          endAt: blockEnd.length === 16 ? `${blockEnd}:00` : blockEnd,
          reason: blockReason,
        }),
      });
      setBlocks(updated.blocks);
      setBlockStart("");
      setBlockEnd("");
      setNotice("Bloqueio adicionado");
    } catch (err) {
      setError((err as ApiError).message);
    }
  }

  async function removeBlock(blockId: string) {
    try {
      const updated = await api<Professional>(
        `/api/professionals/${id}/blocks/${blockId}`,
        { method: "DELETE" },
      );
      setBlocks(updated.blocks);
    } catch (err) {
      setError((err as ApiError).message);
    }
  }

  if (loading) return <SkeletonList />;

  return (
    <div className="animate-rise max-w-2xl">
      <PageHeader
        title="Editar profissional"
        actions={
          <ButtonLink href="/profissional" variant="ghost">
            Voltar
          </ButtonLink>
        }
      />
      <form onSubmit={onSave} className="space-y-6">
        <Field label="Nome">
          <input
            className={inputClass}
            value={name}
            onChange={(e) => setName(e.target.value)}
            required
          />
        </Field>
        <label className="flex items-center gap-2 text-sm">
          <input
            type="checkbox"
            checked={active}
            onChange={(e) => setActive(e.target.checked)}
          />
          Ativo
        </label>

        <div>
          <h2 className="font-display text-xl mb-3">Horários de trabalho</h2>
          <div className="space-y-2">
            {workHours.map((h, idx) => (
              <div
                key={h.dayOfWeek}
                className="grid grid-cols-[110px_1fr_1fr_auto] gap-2 items-center"
              >
                <span className="text-sm">{DAY_NAMES[h.dayOfWeek]}</span>
                <input
                  className={inputClass}
                  type="time"
                  value={h.startTime}
                  disabled={!h.active}
                  onChange={(e) => {
                    const next = [...workHours];
                    next[idx] = { ...h, startTime: e.target.value };
                    setWorkHours(next);
                  }}
                />
                <input
                  className={inputClass}
                  type="time"
                  value={h.endTime}
                  disabled={!h.active}
                  onChange={(e) => {
                    const next = [...workHours];
                    next[idx] = { ...h, endTime: e.target.value };
                    setWorkHours(next);
                  }}
                />
                <label className="text-sm flex items-center gap-1">
                  <input
                    type="checkbox"
                    checked={h.active}
                    onChange={(e) => {
                      const next = [...workHours];
                      next[idx] = { ...h, active: e.target.checked };
                      setWorkHours(next);
                    }}
                  />
                  Ativo
                </label>
              </div>
            ))}
          </div>
        </div>

        <div className="flex flex-wrap gap-2">
          <Button type="submit" disabled={saving}>
            {saving ? "Salvando…" : "Salvar"}
          </Button>
          {active ? (
            <Button type="button" variant="secondary" disabled={saving} onClick={deactivate}>
              Inativar
            </Button>
          ) : null}
          <Button type="button" variant="ghost" onClick={() => router.push("/profissional")}>
            Lista
          </Button>
        </div>
      </form>

      <div className="mt-10">
        <h2 className="font-display text-xl mb-3">Bloqueios</h2>
        <ul className="mb-4 space-y-2">
          {blocks.length === 0 ? (
            <li className="text-sm text-[var(--muted)]">Nenhum bloqueio</li>
          ) : (
            blocks.map((b) => {
              const s = parseLocal(b.startAt);
              const e = parseLocal(b.endAt);
              return (
                <li
                  key={b.id}
                  className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[var(--line)] bg-[var(--panel)]/70 px-5 py-4 text-base"
                >
                  <span>
                    {formatDateShort(s)} {formatTime(s)}–{formatTime(e)} · {b.reason}
                  </span>
                  <Button type="button" variant="ghost" onClick={() => removeBlock(b.id)}>
                    Remover
                  </Button>
                </li>
              );
            })
          )}
        </ul>
        <div className="grid gap-3 md:grid-cols-3">
          <Field label="Início">
            <input
              className={inputClass}
              type="datetime-local"
              value={blockStart}
              onChange={(e) => setBlockStart(e.target.value)}
            />
          </Field>
          <Field label="Fim">
            <input
              className={inputClass}
              type="datetime-local"
              value={blockEnd}
              onChange={(e) => setBlockEnd(e.target.value)}
            />
          </Field>
          <Field label="Motivo">
            <input
              className={inputClass}
              value={blockReason}
              onChange={(e) => setBlockReason(e.target.value)}
            />
          </Field>
        </div>
        <div className="mt-3">
          <Button type="button" variant="secondary" onClick={addBlock}>
            + Bloqueio
          </Button>
        </div>
      </div>

      {notice ? (
        <div className="mt-4">
          <Alert tone="ok">{notice}</Alert>
        </div>
      ) : null}
      {error ? (
        <div className="mt-4">
          <Alert tone="error">{error}</Alert>
        </div>
      ) : null}
    </div>
  );
}
