package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.WhatsAppDtos;
import br.com.esteticadeichmann.web.dto.WhatsAppDtos.ConnectionStatus;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient.ConnectSnapshot;
import br.com.esteticadeichmann.whatsapp.EvolutionWhatsAppClient.InstanceSnapshot;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class WhatsAppConnectionService {

    private final EvolutionWhatsAppClient whatsAppClient;

    public WhatsAppConnectionService(EvolutionWhatsAppClient whatsAppClient) {
        this.whatsAppClient = whatsAppClient;
    }

    public WhatsAppDtos.StatusResponse status() {
        if (!whatsAppClient.isConfigured()) {
            return new WhatsAppDtos.StatusResponse(
                    ConnectionStatus.nao_configurado,
                    null,
                    null,
                    false,
                    "Carol, o WhatsApp ainda não está ligado no servidor. Peça para configurar EVOLUTION_API_URL, EVOLUTION_API_KEY e EVOLUTION_INSTANCE no serviço da API no Render.");
        }

        try {
            InstanceSnapshot snapshot = whatsAppClient.fetchInstanceSnapshot();
            ConnectionStatus status = mapState(snapshot.state(), snapshot.exists());
            String message = switch (status) {
                case conectado -> "WhatsApp conectado e pronto para enviar mensagens.";
                case aguardando_qr -> "Aguardando pareamento no celular (QR ou código).";
                case desconectado -> snapshot.exists()
                        ? "WhatsApp desconectado. Conecte com QR ou código de pareamento."
                        : "Instância ainda não criada. Conecte com QR ou código de pareamento.";
                case nao_configurado -> "WhatsApp não configurado.";
            };

            return new WhatsAppDtos.StatusResponse(
                    status,
                    snapshot.phoneNumber(),
                    snapshot.instanceName(),
                    true,
                    message);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Falha ao consultar o WhatsApp: " + ex.getMessage());
        }
    }

    public WhatsAppDtos.ConnectResponse connect(WhatsAppDtos.ConnectRequest request) {
        if (!whatsAppClient.isConfigured()) {
            throw ApiException.badRequest(
                    "WhatsApp ainda não está configurado no servidor (EVOLUTION_API_URL / KEY / INSTANCE no Render).");
        }

        String rawNumber = request == null ? null : request.number();
        boolean pairingByCode = rawNumber != null && !rawNumber.isBlank();

        try {
            ConnectSnapshot snapshot;
            if (pairingByCode) {
                String number = normalizeBrazilWhatsAppNumber(rawNumber);
                snapshot = whatsAppClient.connectWithPairingCode(number);
            } else {
                snapshot = whatsAppClient.connectWithQr();
            }

            ConnectionStatus status = mapState(snapshot.state(), true);

            if (status == ConnectionStatus.conectado) {
                return new WhatsAppDtos.ConnectResponse(
                        status,
                        null,
                        null,
                        snapshot.phoneNumber(),
                        snapshot.instanceName(),
                        "WhatsApp já está conectado.");
            }

            String qr = blankToNull(snapshot.qrBase64());
            String pairingCode = blankToNull(snapshot.pairingCode());

            if (pairingByCode) {
                if (pairingCode == null) {
                    throw ApiException.badRequest(
                            "A Evolution não devolveu o código de pareamento agora (instância "
                                    + snapshot.instanceName()
                                    + "). Aguarde alguns segundos e tente de novo.");
                }
                return new WhatsAppDtos.ConnectResponse(
                        ConnectionStatus.aguardando_qr,
                        qr,
                        pairingCode,
                        snapshot.phoneNumber(),
                        snapshot.instanceName(),
                        "Digite este código no celular: WhatsApp → Aparelhos conectados → Conectar com número de telefone.");
            }

            if (qr == null) {
                throw ApiException.badRequest(
                        "A Evolution não devolveu o QR agora (instância "
                                + snapshot.instanceName()
                                + "). Aguarde alguns segundos e clique em Gerar novo QR.");
            }

            return new WhatsAppDtos.ConnectResponse(
                    ConnectionStatus.aguardando_qr,
                    qr,
                    pairingCode,
                    snapshot.phoneNumber(),
                    snapshot.instanceName(),
                    "Escaneie o QR no WhatsApp do celular (Aparelhos conectados).");
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Falha ao conectar o WhatsApp: " + ex.getMessage());
        }
    }

    public WhatsAppDtos.LogoutResponse logout() {
        if (!whatsAppClient.isConfigured()) {
            throw ApiException.badRequest(
                    "WhatsApp ainda não está configurado no servidor (EVOLUTION_API_URL / KEY / INSTANCE no Render).");
        }

        try {
            whatsAppClient.logout();
            return new WhatsAppDtos.LogoutResponse(
                    ConnectionStatus.desconectado,
                    whatsAppClient.instanceName(),
                    "WhatsApp desconectado. Você pode conectar de novo quando quiser.");
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Falha ao desconectar o WhatsApp: " + ex.getMessage());
        }
    }

    /**
     * Digits only; prepends 55 when the user types DDD+number (10–11 digits).
     * Accepts 12–13 digits total (55 + DDD + 8/9).
     */
    static String normalizeBrazilWhatsAppNumber(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.badRequest("Informe o número do WhatsApp (DDI 55 + DDD + número).");
        }
        String digits = raw.replaceAll("\\D", "");
        if (digits.isBlank()) {
            throw ApiException.badRequest("Use só dígitos no número (ex.: 5511999998888).");
        }
        if (!digits.startsWith("55")) {
            if (digits.length() >= 10 && digits.length() <= 11) {
                digits = "55" + digits;
            } else {
                throw ApiException.badRequest(
                        "Número inválido. Informe com DDI 55 (ex.: 5511999998888) ou só DDD+número.");
            }
        }
        if (digits.length() < 12 || digits.length() > 13) {
            throw ApiException.badRequest(
                    "Número inválido. Use 55 + DDD (2 dígitos) + telefone (8 ou 9 dígitos).");
        }
        return digits;
    }

    static ConnectionStatus mapState(String rawState, boolean exists) {
        if (!exists || rawState == null || rawState.isBlank() || "missing".equalsIgnoreCase(rawState)) {
            return ConnectionStatus.desconectado;
        }
        String state = rawState.trim().toLowerCase();
        return switch (state) {
            case "open", "connected" -> ConnectionStatus.conectado;
            case "connecting", "qr", "pair", "pairing" -> ConnectionStatus.aguardando_qr;
            default -> ConnectionStatus.desconectado;
        };
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
