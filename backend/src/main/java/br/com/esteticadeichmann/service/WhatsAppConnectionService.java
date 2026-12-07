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
                case aguardando_qr -> "Aguardando leitura do QR no celular.";
                case desconectado -> snapshot.exists()
                        ? "WhatsApp desconectado. Clique em Conectar para gerar o QR."
                        : "Instância ainda não criada. Clique em Conectar para preparar o QR.";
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

    public WhatsAppDtos.ConnectResponse connect() {
        if (!whatsAppClient.isConfigured()) {
            throw ApiException.badRequest(
                    "WhatsApp ainda não está configurado no servidor (EVOLUTION_API_URL / KEY / INSTANCE no Render).");
        }

        try {
            ConnectSnapshot snapshot = whatsAppClient.connectWithQr();
            ConnectionStatus status = mapState(snapshot.state(), true);

            if (status == ConnectionStatus.conectado) {
                return new WhatsAppDtos.ConnectResponse(
                        status,
                        null,
                        snapshot.phoneNumber(),
                        snapshot.instanceName(),
                        "WhatsApp já está conectado.");
            }

            if (snapshot.qrBase64() == null || snapshot.qrBase64().isBlank()) {
                throw ApiException.badRequest(
                        "A Evolution não devolveu o QR agora (instância "
                                + snapshot.instanceName()
                                + "). Aguarde alguns segundos e clique em Gerar novo QR.");
            }

            return new WhatsAppDtos.ConnectResponse(
                    ConnectionStatus.aguardando_qr,
                    snapshot.qrBase64(),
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
}
