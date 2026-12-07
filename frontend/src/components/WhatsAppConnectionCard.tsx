"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import { api, ApiError } from "@/lib/api";
import type { WhatsAppConnectResponse, WhatsAppConnectionStatus, WhatsAppStatus } from "@/lib/types";
import { Alert, Button, cardClass } from "@/components/ui";

const POLL_MS = 3500;

function statusLabel(status: WhatsAppConnectionStatus): string {
  switch (status) {
    case "conectado":
      return "Conectado";
    case "aguardando_qr":
      return "Aguardando QR";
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

export function WhatsAppConnectionCard() {
  const [status, setStatus] = useState<WhatsAppStatus | null>(null);
  const [qrBase64, setQrBase64] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [confirmLogout, setConfirmLogout] = useState(false);
  const pollRef = useRef<ReturnType<typeof setInterval> | null>(null);
  const showQr = Boolean(qrBase64) || status?.status === "aguardando_qr";

  const stopPolling = useCallback(() => {
    if (pollRef.current) {
      clearInterval(pollRef.current);
      pollRef.current = null;
    }
  }, []);

  const loadStatus = useCallback(async (opts?: { quiet?: boolean }) => {
    if (!opts?.quiet) setError(null);
    try {
      const next = await api<WhatsAppStatus>("/api/whatsapp/status");
      setStatus(next);
      if (next.status === "conectado") {
        setQrBase64(null);
        stopPolling();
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
  }, [stopPolling]);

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
    if (showQr && status?.status !== "conectado") {
      startPolling();
    }
    if (status?.status === "conectado") {
      stopPolling();
    }
  }, [showQr, status?.status, startPolling, stopPolling]);

  async function connect(refresh = false) {
    setBusy(true);
    setError(null);
    setInfo(null);
    setConfirmLogout(false);
    try {
      const result = await api<WhatsAppConnectResponse>("/api/whatsapp/connect", {
        method: "POST",
      });
      setStatus({
        status: result.status,
        phoneNumber: result.phoneNumber,
        instanceName: result.instanceName,
        configured: true,
        message: result.message,
      });
      if (result.qrBase64) {
        setQrBase64(result.qrBase64);
        startPolling();
        setInfo(
          refresh
            ? "Novo QR gerado — escaneie no celular, Carol."
            : "Escaneie o QR no celular (WhatsApp → Aparelhos conectados).",
        );
      } else if (result.status === "conectado") {
        setQrBase64(null);
        stopPolling();
        setInfo("WhatsApp já estava conectado.");
      }
    } catch (err) {
      setError((err as ApiError).message || "Não foi possível gerar o QR");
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
      setQrBase64(null);
      stopPolling();
      setConfirmLogout(false);
      setInfo(result.message || "WhatsApp desconectado.");
      await loadStatus({ quiet: true });
    } catch (err) {
      setError((err as ApiError).message || "Não foi possível desconectar");
    } finally {
      setBusy(false);
    }
  }

  const current = status?.status ?? "desconectado";
  const phone = formatPhone(status?.phoneNumber);
  const configured = status?.configured !== false;

  return (
    <div className={`${cardClass} mb-6 space-y-4`}>
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="font-display text-xl text-[var(--ink)]">WhatsApp</h2>
          <p className="mt-1 text-sm text-[var(--muted)]">
            Conecte o número da clínica para lembretes, aniversários e campanhas.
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
              No celular, Carol: abra o WhatsApp → <strong className="font-medium text-[var(--ink)]">Aparelhos conectados</strong> → Conectar um aparelho → aponte para este QR.
            </p>
            <p>O código expira rápido — use “Gerar novo QR” se precisar.</p>
          </div>
        </div>
      ) : null}

      <div className="flex flex-wrap gap-2.5">
        {configured && current !== "conectado" && !qrBase64 ? (
          <Button disabled={busy} onClick={() => connect(false)}>
            {busy ? "Gerando…" : "Conectar"}
          </Button>
        ) : null}

        {configured && qrBase64 && current !== "conectado" ? (
          <Button variant="secondary" disabled={busy} onClick={() => connect(true)}>
            {busy ? "Gerando…" : "Gerar novo QR"}
          </Button>
        ) : null}

        {configured && current === "conectado" ? (
          !confirmLogout ? (
            <Button variant="danger" disabled={busy} onClick={() => setConfirmLogout(true)}>
              Desconectar
            </Button>
          ) : (
            <>
              <Button variant="danger" disabled={busy} onClick={logout}>
                {busy ? "Desconectando…" : "Confirmar desconexão"}
              </Button>
              <Button
                variant="ghost"
                disabled={busy}
                onClick={() => setConfirmLogout(false)}
              >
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
