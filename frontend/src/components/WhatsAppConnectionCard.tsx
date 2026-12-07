"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { api, ApiError } from "@/lib/api";
import type { WhatsAppConnectResponse, WhatsAppConnectionStatus, WhatsAppStatus } from "@/lib/types";
import { Alert, Button, Field, cardClass, inputClass } from "@/components/ui";

const POLL_MS = 3500;

function statusLabel(status: WhatsAppConnectionStatus): string {
  switch (status) {
    case "conectado":
      return "Conectado";
    case "aguardando_qr":
      return "Aguardando conexão";
    case "nao_configurado":
      return "Não configurado";
    default:
      return "Desconectado";
  }
}

function statusTone(status: WhatsAppConnectionStatus): string {
  switch (status) {
    case "conectado":
      return "bg-emerald-100 text-emerald-800";
    case "aguardando_qr":
      return "bg-amber-100 text-amber-900";
    case "nao_configurado":
      return "bg-stone-100 text-stone-700";
    default:
      return "bg-rose-100 text-rose-800";
  }
}

function formatPhone(phone?: string | null): string | null {
  if (!phone) return null;
  const digits = phone.replace(/\D/g, "");
  if (digits.length === 13 && digits.startsWith("55")) {
    return `+${digits.slice(0, 2)} (${digits.slice(2, 4)}) ${digits.slice(4, 9)}-${digits.slice(9)}`;
  }
  if (digits.length === 12 && digits.startsWith("55")) {
    return `+${digits.slice(0, 2)} (${digits.slice(2, 4)}) ${digits.slice(4, 8)}-${digits.slice(8)}`;
  }
  return digits || phone;
}

/** Digits only; prepend 55 for DDD+number. Mirrors backend validation. */
function normalizeBrazilWhatsAppNumber(raw: string): string | null {
  const digits = raw.replace(/\D/g, "");
  if (!digits) return null;
  let normalized = digits;
  if (!normalized.startsWith("55")) {
    if (normalized.length >= 10 && normalized.length <= 11) {
      normalized = `55${normalized}`;
    } else {
      return null;
    }
  }
  if (normalized.length < 12 || normalized.length > 13) return null;
  return normalized;
}

export function WhatsAppConnectionCard() {
  const [status, setStatus] = useState<WhatsAppStatus | null>(null);
  const [qrBase64, setQrBase64] = useState<string | null>(null);
  const [pairingCode, setPairingCode] = useState<string | null>(null);
  const [phoneDraft, setPhoneDraft] = useState("");
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [confirmLogout, setConfirmLogout] = useState(false);
  const [copied, setCopied] = useState(false);
  const pollRef = useRef<ReturnType<typeof setInterval> | null>(null);

  const pendingPairing =
    Boolean(qrBase64) || Boolean(pairingCode) || status?.status === "aguardando_qr";
  const showDisconnect =
    status?.configured !== false &&
    (status?.status === "conectado" || pendingPairing);

  const stopPolling = useCallback(() => {
    if (pollRef.current) {
      clearInterval(pollRef.current);
      pollRef.current = null;
    }
  }, []);

  const resetPairingUi = useCallback(() => {
    setQrBase64(null);
    setPairingCode(null);
    setCopied(false);
    setConfirmLogout(false);
  }, []);

  const loadStatus = useCallback(
    async (opts?: { quiet?: boolean }) => {
      if (!opts?.quiet) setError(null);
      try {
        const next = await api<WhatsAppStatus>("/api/whatsapp/status");
        setStatus(next);
        if (next.status === "conectado") {
          resetPairingUi();
          stopPolling();
        }
        if (next.status === "desconectado" || next.status === "nao_configurado") {
          // Keep local QR/code only while still awaiting; clear if Evolution says idle.
          if (!opts?.quiet) {
            /* leave pairing UI if user just generated it; quiet polls don't wipe */
          }
        }
        return next;
      } catch (err) {
        if (!opts?.quiet) {
          setError((err as ApiError).message || "Falha ao consultar o WhatsApp");
        }
        return null;
      } finally {
        setLoading(false);
      }
    },
    [resetPairingUi, stopPolling],
  );

  const startPolling = useCallback(() => {
    stopPolling();
    pollRef.current = setInterval(() => {
      void loadStatus({ quiet: true });
    }, POLL_MS);
  }, [loadStatus, stopPolling]);

  useEffect(() => {
    void loadStatus();
    return () => stopPolling();
  }, [loadStatus, stopPolling]);

  useEffect(() => {
    if (pendingPairing && status?.status !== "conectado") {
      startPolling();
    }
    if (status?.status === "conectado") {
      stopPolling();
    }
  }, [pendingPairing, status?.status, startPolling, stopPolling]);

  function applyConnectResult(result: WhatsAppConnectResponse, mode: "qr" | "code", refresh: boolean) {
    setStatus({
      status: result.status,
      phoneNumber: result.phoneNumber,
      instanceName: result.instanceName,
      configured: true,
      message: result.message,
    });
    if (result.status === "conectado") {
      resetPairingUi();
      stopPolling();
      setInfo("WhatsApp já estava conectado.");
      return;
    }
    if (result.qrBase64) setQrBase64(result.qrBase64);
    else if (mode === "qr") setQrBase64(null);
    if (result.pairingCode) setPairingCode(result.pairingCode);
    else if (mode === "code") setPairingCode(null);
    startPolling();
    if (mode === "code" && result.pairingCode) {
      setInfo(
        refresh
          ? "Novo código gerado — digite no celular."
          : "Código pronto — WhatsApp → Aparelhos conectados → Conectar com número de telefone.",
      );
    } else if (mode === "qr" && result.qrBase64) {
      setInfo(
        refresh
          ? "Novo QR gerado — escaneie no celular, Carol."
          : "Escaneie o QR no celular (WhatsApp → Aparelhos conectados).",
      );
    }
  }

  async function connectQr(refresh = false) {
    setBusy(true);
    setError(null);
    setInfo(null);
    setConfirmLogout(false);
    setCopied(false);
    try {
      const result = await api<WhatsAppConnectResponse>("/api/whatsapp/connect", {
        method: "POST",
        body: JSON.stringify({}),
      });
      applyConnectResult(result, "qr", refresh);
    } catch (err) {
      setError((err as ApiError).message || "Não foi possível gerar o QR");
    } finally {
      setBusy(false);
    }
  }

  async function connectByCode() {
    const normalized = normalizeBrazilWhatsAppNumber(phoneDraft);
    if (!normalized) {
      setError("Informe o número com DDI 55 + DDD + telefone (só dígitos). Ex.: 5511999998888");
      return;
    }
    setBusy(true);
    setError(null);
    setInfo(null);
    setConfirmLogout(false);
    setCopied(false);
    try {
      const result = await api<WhatsAppConnectResponse>("/api/whatsapp/connect", {
        method: "POST",
        body: JSON.stringify({ number: normalized }),
      });
      setPhoneDraft(normalized);
      applyConnectResult(result, "code", Boolean(pairingCode));
    } catch (err) {
      setError((err as ApiError).message || "Não foi possível gerar o código");
    } finally {
      setBusy(false);
    }
  }

  async function logout() {
    setBusy(true);
    setError(null);
    setInfo(null);
    try {
      const result = await api<{ status: WhatsAppConnectionStatus; message: string }>(
        "/api/whatsapp/logout",
        { method: "POST" },
      );
      resetPairingUi();
      stopPolling();
      setStatus({
        status: "desconectado",
        phoneNumber: null,
        instanceName: status?.instanceName ?? null,
        configured: true,
        message: result.message || "WhatsApp desconectado.",
      });
      setInfo(result.message || "WhatsApp desconectado.");
      await loadStatus({ quiet: true });
    } catch (err) {
      setError((err as ApiError).message || "Não foi possível desconectar");
    } finally {
      setBusy(false);
    }
  }

  async function copyPairingCode() {
    if (!pairingCode) return;
    try {
      await navigator.clipboard.writeText(pairingCode);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      setError("Não foi possível copiar — selecione o código e copie manualmente.");
    }
  }

  const current = status?.status ?? "desconectado";
  const phone = formatPhone(status?.phoneNumber);
  const configured = status?.configured !== false;
  const phoneValid = Boolean(normalizeBrazilWhatsAppNumber(phoneDraft));

  return (
    <div className={`${cardClass} mb-6 space-y-4`}>
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="font-display text-xl text-[var(--ink)]">WhatsApp</h2>
          <p className="mt-1 text-sm text-[var(--muted)]">
            Conecte o número da clínica para lembretes, aniversários e campanhas — por QR ou código.
          </p>
        </div>
        {!loading ? (
          <span
            className={`inline-flex rounded-lg px-2.5 py-1 text-sm font-medium ${statusTone(current)}`}
          >
            {statusLabel(current)}
          </span>
        ) : null}
      </div>

      {loading ? <p className="text-base text-[var(--muted)]">Consultando conexão…</p> : null}

      {!loading && phone && current === "conectado" ? (
        <p className="text-base text-[var(--ink)]">
          Número conectado: <span className="font-medium">{phone}</span>
        </p>
      ) : null}

      {!loading && status?.instanceName && configured ? (
        <p className="text-sm text-[var(--muted)]">Instância: {status.instanceName}</p>
      ) : null}

      {!loading && status?.message ? (
        <p className="text-sm text-[var(--muted)]">{status.message}</p>
      ) : null}

      {!loading && configured && current !== "conectado" ? (
        <div className="space-y-3 rounded-lg border border-[var(--line)] bg-white/60 px-4 py-4">
          <Field
            label="Número do WhatsApp"
            hint="Só dígitos. DDI 55 é preenchido se você digitar DDD + número."
          >
            <input
              className={inputClass}
              inputMode="numeric"
              autoComplete="tel"
              placeholder="5511999998888"
              value={phoneDraft}
              onChange={(e) => setPhoneDraft(e.target.value.replace(/[^\d\s()+-]/g, ""))}
            />
          </Field>
          <Button disabled={busy || !phoneValid} onClick={connectByCode}>
            {busy && !qrBase64 ? "Gerando código…" : "Conectar por código"}
          </Button>
        </div>
      ) : null}

      {pairingCode && current !== "conectado" ? (
        <div className="space-y-3 rounded-lg border border-[var(--accent-soft)] bg-[var(--accent-soft)]/40 px-4 py-5">
          <p className="text-sm text-[var(--muted)]">Código de pareamento</p>
          <div className="flex flex-wrap items-center gap-3">
            <p className="font-display text-4xl tracking-[0.2em] text-[var(--ink)] md:text-5xl">
              {pairingCode}
            </p>
            <Button variant="secondary" type="button" disabled={busy} onClick={copyPairingCode}>
              {copied ? "Copiado" : "Copiar"}
            </Button>
          </div>
          <p className="max-w-lg text-sm text-[var(--muted)]">
            No celular: WhatsApp →{" "}
            <strong className="font-medium text-[var(--ink)]">Aparelhos conectados</strong> →{" "}
            <strong className="font-medium text-[var(--ink)]">Conectar com número de telefone</strong>{" "}
            → digite este código.
          </p>
        </div>
      ) : null}

      {qrBase64 && current !== "conectado" ? (
        <div className="flex flex-col items-start gap-3 sm:flex-row sm:items-center">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img
            src={qrBase64}
            alt="QR Code do WhatsApp"
            className="h-52 w-52 rounded-lg border border-[var(--line)] bg-white p-2 shadow-sm"
          />
          <div className="max-w-sm space-y-2 text-sm text-[var(--muted)]">
            <p>
              Ou escaneie o QR: WhatsApp →{" "}
              <strong className="font-medium text-[var(--ink)]">Aparelhos conectados</strong> →
              Conectar um aparelho.
            </p>
            <p>O QR expira rápido — use “Gerar novo QR” se precisar.</p>
          </div>
        </div>
      ) : null}

      <div className="flex flex-wrap gap-2.5">
        {configured && current !== "conectado" && !qrBase64 ? (
          <Button variant="secondary" disabled={busy} onClick={() => connectQr(false)}>
            {busy && !pairingCode ? "Gerando QR…" : "Conectar com QR"}
          </Button>
        ) : null}

        {configured && qrBase64 && current !== "conectado" ? (
          <Button variant="secondary" disabled={busy} onClick={() => connectQr(true)}>
            {busy ? "Gerando…" : "Gerar novo QR"}
          </Button>
        ) : null}

        {configured && pairingCode && current !== "conectado" ? (
          <Button variant="secondary" disabled={busy || !phoneValid} onClick={connectByCode}>
            {busy ? "Gerando…" : "Gerar novo código"}
          </Button>
        ) : null}

        {showDisconnect ? (
          !confirmLogout ? (
            <Button variant="danger" disabled={busy} onClick={() => setConfirmLogout(true)}>
              Desconectar
            </Button>
          ) : (
            <>
              <Button variant="danger" disabled={busy} onClick={logout}>
                {busy ? "Desconectando…" : "Confirmar desconexão"}
              </Button>
              <Button variant="ghost" disabled={busy} onClick={() => setConfirmLogout(false)}>
                Cancelar
              </Button>
            </>
          )
        ) : null}

        {configured ? (
          <Button variant="ghost" disabled={busy || loading} onClick={() => loadStatus()}>
            Atualizar
          </Button>
        ) : null}
      </div>

      {error ? <Alert tone="error">{error}</Alert> : null}
      {info ? <Alert tone="ok">{info}</Alert> : null}
    </div>
  );
}
