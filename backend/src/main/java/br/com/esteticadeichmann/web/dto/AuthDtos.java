package br.com.esteticadeichmann.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record LoginRequest(
            @NotBlank String username,
            @NotBlank String password) {}

    public record SetupPasswordRequest(
            @NotBlank String username,
            @NotBlank String inviteCode,
            @NotBlank @Size(min = 8, max = 72, message = "Senha deve ter entre 8 e 72 caracteres")
                    String password) {}

    public record AuthStatusResponse(boolean needsPasswordSetup) {}

    public record ForgotPasswordRequest(@NotBlank String username) {}

    /**
     * Forgot-password lookup. {@code mailerConfigured} is always false until SMTP exists.
     * Unknown usernames get a generic message (no account leak).
     */
    public record ForgotPasswordResponse(
            boolean needsPasswordSetup,
            boolean hasEmail,
            boolean mailerConfigured,
            boolean canResetWithCode,
            String message) {}

    public record ResetPasswordRequest(
            @NotBlank String username,
            @NotBlank String resetCode,
            @NotBlank @Size(min = 8, max = 72, message = "Senha deve ter entre 8 e 72 caracteres")
                    String password) {}

    public record LoginResponse(String token, String name, String username) {}

    public record MeResponse(String id, String name, String username) {}
}
