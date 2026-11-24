package br.com.esteticadeichmann.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password) {}

    public record SetupPasswordRequest(
            @NotBlank @Email String email,
            @NotBlank String inviteCode,
            @NotBlank @Size(min = 8, max = 72, message = "Senha deve ter entre 8 e 72 caracteres")
                    String password) {}

    public record AuthStatusResponse(boolean needsPasswordSetup) {}

    public record LoginResponse(String token, String name, String email) {}

    public record MeResponse(String id, String name, String email) {}
}
