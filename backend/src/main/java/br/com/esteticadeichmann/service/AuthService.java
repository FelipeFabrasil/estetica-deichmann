package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.config.AppProperties;
import br.com.esteticadeichmann.domain.OwnerUser;
import br.com.esteticadeichmann.repository.OwnerUserRepository;
import br.com.esteticadeichmann.security.JwtService;
import br.com.esteticadeichmann.security.OwnerUserDetails;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.AuthDtos;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final OwnerUserRepository ownerUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties appProperties;

    public AuthService(
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            OwnerUserRepository ownerUserRepository,
            PasswordEncoder passwordEncoder,
            AppProperties appProperties) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.ownerUserRepository = ownerUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.appProperties = appProperties;
    }

    public AuthDtos.LoginResponse login(AuthDtos.LoginRequest request) {
        String username = normalizeUsername(request.username());
        OwnerUser owner = ownerUserRepository
                .findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Credenciais inválidas"));
        if (owner.needsPasswordSetup()) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "Primeiro acesso: defina sua senha com o código de convite");
        }
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(owner.getUsername(), request.password()));
        OwnerUserDetails user = (OwnerUserDetails) auth.getPrincipal();
        return issueToken(user);
    }

    /**
     * Whether the given username still needs first-access password setup.
     * Unknown usernames return {@code false} (same as "already set") to avoid leaking accounts.
     */
    public AuthDtos.AuthStatusResponse status(String username) {
        if (username == null || username.isBlank()) {
            return new AuthDtos.AuthStatusResponse(false);
        }
        boolean needs = ownerUserRepository
                .findByUsernameIgnoreCase(normalizeUsername(username))
                .map(OwnerUser::needsPasswordSetup)
                .orElse(false);
        return new AuthDtos.AuthStatusResponse(needs);
    }

    @Transactional
    public AuthDtos.LoginResponse setupPassword(AuthDtos.SetupPasswordRequest request) {
        String username = normalizeUsername(request.username());
        OwnerUser owner = ownerUserRepository
                .findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Não foi possível definir a senha"));

        if (!owner.needsPasswordSetup()) {
            throw ApiException.conflict("Senha já definida. Faça login com usuário e senha.");
        }

        String expected = appProperties.getSeed().getOwnerInviteCode();
        if (expected == null || expected.isBlank() || !inviteCodeMatches(expected, request.inviteCode())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Código de convite inválido");
        }

        String password = request.password();
        if (password == null || password.length() < 8) {
            throw ApiException.badRequest("Senha deve ter pelo menos 8 caracteres");
        }

        owner.setPasswordHash(passwordEncoder.encode(password));
        owner.setMustChangePassword(false);
        ownerUserRepository.save(owner);

        OwnerUserDetails user = new OwnerUserDetails(owner);
        return issueToken(user);
    }

    /**
     * Lookup for the forgot-password screen. There is no mailer: reset always uses the
     * admin code. Missing email is reported clearly so users like {@code felipe} are not
     * sent down an email path that cannot work.
     */
    public AuthDtos.ForgotPasswordResponse forgotPassword(String username) {
        if (username == null || username.isBlank()) {
            throw ApiException.badRequest("Informe o usuário");
        }
        var ownerOpt = ownerUserRepository.findByUsernameIgnoreCase(normalizeUsername(username));
        if (ownerOpt.isEmpty()) {
            return new AuthDtos.ForgotPasswordResponse(
                    false,
                    false,
                    false,
                    true,
                    "Se este usuário existir, use o código administrativo de redefinição e escolha uma nova senha. E-mail não é necessário.");
        }
        OwnerUser owner = ownerOpt.get();
        if (owner.needsPasswordSetup()) {
            return new AuthDtos.ForgotPasswordResponse(
                    true,
                    hasEmail(owner),
                    false,
                    false,
                    "Este usuário ainda não criou a senha. Use o primeiro acesso com o código de convite.");
        }
        if (!hasEmail(owner)) {
            return new AuthDtos.ForgotPasswordResponse(
                    false,
                    false,
                    false,
                    true,
                    "Este usuário não tem e-mail cadastrado. Não é possível enviar um link. Redefina a senha com o código administrativo de redefinição.");
        }
        return new AuthDtos.ForgotPasswordResponse(
                false,
                true,
                false,
                true,
                "Este aplicativo ainda não envia e-mail. Redefina a senha com o código administrativo de redefinição.");
    }

    @Transactional
    public AuthDtos.LoginResponse resetPassword(AuthDtos.ResetPasswordRequest request) {
        String username = normalizeUsername(request.username());
        OwnerUser owner = ownerUserRepository
                .findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Não foi possível redefinir a senha"));

        if (owner.needsPasswordSetup()) {
            throw ApiException.conflict("Ainda não há senha. Use o primeiro acesso com o código de convite.");
        }

        String expected = resolvedResetCode();
        if (expected == null || expected.isBlank() || !inviteCodeMatches(expected, request.resetCode())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Código de redefinição inválido");
        }

        String password = request.password();
        if (password == null || password.length() < 8) {
            throw ApiException.badRequest("Senha deve ter pelo menos 8 caracteres");
        }

        owner.setPasswordHash(passwordEncoder.encode(password));
        owner.setMustChangePassword(false);
        ownerUserRepository.save(owner);

        return issueToken(new OwnerUserDetails(owner));
    }

    private String resolvedResetCode() {
        String dedicated = appProperties.getSeed().getOwnerPasswordResetCode();
        if (dedicated != null && !dedicated.isBlank()) {
            return dedicated;
        }
        return appProperties.getSeed().getOwnerInviteCode();
    }

    private static boolean hasEmail(OwnerUser owner) {
        return owner.getEmail() != null && !owner.getEmail().isBlank();
    }

    private AuthDtos.LoginResponse issueToken(OwnerUserDetails user) {
        String token = jwtService.generateToken(user.getId(), user.getUsername(), user.getName());
        return new AuthDtos.LoginResponse(token, user.getName(), user.getUsername());
    }

    private static String normalizeUsername(String username) {
        return username == null ? "" : username.trim().toLowerCase();
    }

    private static boolean inviteCodeMatches(String expected, String provided) {
        if (provided == null) {
            return false;
        }
        byte[] a = expected.strip().getBytes(StandardCharsets.UTF_8);
        byte[] b = provided.strip().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(a, b);
    }
}
