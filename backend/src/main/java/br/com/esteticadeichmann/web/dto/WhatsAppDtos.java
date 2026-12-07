package br.com.esteticadeichmann.web.dto;

public final class WhatsAppDtos {

    private WhatsAppDtos() {}

    /**
     * Connection lifecycle for the clinic WhatsApp (Evolution instance).
     * Values match the UI labels Carol sees.
     */
    public enum ConnectionStatus {
        conectado,
        aguardando_qr,
        desconectado,
        nao_configurado
    }

    public record StatusResponse(
            ConnectionStatus status,
            String phoneNumber,
            String instanceName,
            boolean configured,
            String message) {}

    /** Optional body for POST /connect — omit or leave number blank for QR. */
    public record ConnectRequest(String number) {}

    public record ConnectResponse(
            ConnectionStatus status,
            String qrBase64,
            String pairingCode,
            String phoneNumber,
            String instanceName,
            String message) {}

    public record LogoutResponse(
            ConnectionStatus status,
            String instanceName,
            String message) {}
}
