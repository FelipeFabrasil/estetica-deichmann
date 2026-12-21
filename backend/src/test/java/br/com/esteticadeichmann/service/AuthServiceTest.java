package br.com.esteticadeichmann.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.esteticadeichmann.config.AppProperties;
import br.com.esteticadeichmann.domain.OwnerUser;
import br.com.esteticadeichmann.repository.OwnerUserRepository;
import br.com.esteticadeichmann.security.JwtService;
import br.com.esteticadeichmann.web.ApiException;
import br.com.esteticadeichmann.web.dto.AuthDtos;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {

    private OwnerUserRepository ownerUserRepository;
    private JwtService jwtService;
    private AppProperties appProperties;
    private PasswordEncoder passwordEncoder;
    private AuthService service;

    @BeforeEach
    void setUp() {
        ownerUserRepository = mock(OwnerUserRepository.class);
        jwtService = mock(JwtService.class);
        appProperties = new AppProperties();
        appProperties.getSeed().setOwnerInviteCode("carol-primeira-senha");
        appProperties.getSeed().setOwnerPasswordResetCode("");
        passwordEncoder = new BCryptPasswordEncoder();
        service = new AuthService(
                mock(AuthenticationManager.class),
                jwtService,
                ownerUserRepository,
                passwordEncoder,
                appProperties);
        when(jwtService.generateToken(any(), any(), any())).thenReturn("token");
    }

    @Test
    void forgotPassword_unknownUser_doesNotLeakAccount() {
        when(ownerUserRepository.findByUsernameIgnoreCase("ninguem")).thenReturn(Optional.empty());

        AuthDtos.ForgotPasswordResponse response = service.forgotPassword("ninguem");

        assertFalse(response.needsPasswordSetup());
        assertFalse(response.hasEmail());
        assertFalse(response.mailerConfigured());
        assertTrue(response.canResetWithCode());
        assertTrue(response.message().contains("Se este usuário existir"));
    }

    @Test
    void forgotPassword_felipeWithoutEmail_explainsMissingEmail() {
        OwnerUser felipe = owner("felipe", null, passwordEncoder.encode("senha-antiga"));
        when(ownerUserRepository.findByUsernameIgnoreCase("felipe")).thenReturn(Optional.of(felipe));

        AuthDtos.ForgotPasswordResponse response = service.forgotPassword("Felipe");

        assertFalse(response.needsPasswordSetup());
        assertFalse(response.hasEmail());
        assertFalse(response.mailerConfigured());
        assertTrue(response.canResetWithCode());
        assertTrue(response.message().contains("não tem e-mail"));
    }

    @Test
    void forgotPassword_carolWithEmail_saysMailerMissing() {
        OwnerUser carol = owner("carol", "dona@esteticadeichmann.com.br", passwordEncoder.encode("senha-antiga"));
        when(ownerUserRepository.findByUsernameIgnoreCase("carol")).thenReturn(Optional.of(carol));

        AuthDtos.ForgotPasswordResponse response = service.forgotPassword("carol");

        assertTrue(response.hasEmail());
        assertFalse(response.mailerConfigured());
        assertTrue(response.message().contains("não envia e-mail"));
    }

    @Test
    void forgotPassword_firstAccess_pointsToInviteSetup() {
        OwnerUser carol = owner("carol", "dona@esteticadeichmann.com.br", null);
        carol.setMustChangePassword(true);
        when(ownerUserRepository.findByUsernameIgnoreCase("carol")).thenReturn(Optional.of(carol));

        AuthDtos.ForgotPasswordResponse response = service.forgotPassword("carol");

        assertTrue(response.needsPasswordSetup());
        assertFalse(response.canResetWithCode());
    }

    @Test
    void resetPassword_withInviteFallback_updatesHashAndDoesNotExposePassword() {
        OwnerUser felipe = owner("felipe", null, passwordEncoder.encode("senha-antiga"));
        when(ownerUserRepository.findByUsernameIgnoreCase("felipe")).thenReturn(Optional.of(felipe));

        AuthDtos.LoginResponse response = service.resetPassword(
                new AuthDtos.ResetPasswordRequest("felipe", "carol-primeira-senha", "nova-senha-ok"));

        assertEquals("token", response.token());
        assertEquals("felipe", response.username());
        assertTrue(passwordEncoder.matches("nova-senha-ok", felipe.getPasswordHash()));
        assertFalse(passwordEncoder.matches("senha-antiga", felipe.getPasswordHash()));
        verify(ownerUserRepository).save(felipe);
    }

    @Test
    void resetPassword_prefersDedicatedResetCode() {
        appProperties.getSeed().setOwnerPasswordResetCode("codigo-admin-reset");
        OwnerUser carol = owner("carol", "dona@esteticadeichmann.com.br", passwordEncoder.encode("senha-antiga"));
        when(ownerUserRepository.findByUsernameIgnoreCase("carol")).thenReturn(Optional.of(carol));

        service.resetPassword(new AuthDtos.ResetPasswordRequest("carol", "codigo-admin-reset", "nova-senha-ok"));

        assertTrue(passwordEncoder.matches("nova-senha-ok", carol.getPasswordHash()));
    }

    @Test
    void resetPassword_rejectsInviteWhenDedicatedCodeIsSet() {
        appProperties.getSeed().setOwnerPasswordResetCode("codigo-admin-reset");
        OwnerUser carol = owner("carol", "dona@esteticadeichmann.com.br", passwordEncoder.encode("senha-antiga"));
        when(ownerUserRepository.findByUsernameIgnoreCase("carol")).thenReturn(Optional.of(carol));

        ApiException ex = assertThrows(
                ApiException.class,
                () -> service.resetPassword(
                        new AuthDtos.ResetPasswordRequest("carol", "carol-primeira-senha", "nova-senha-ok")));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        verify(ownerUserRepository, never()).save(any());
    }

    @Test
    void resetPassword_rejectsWrongCode() {
        OwnerUser felipe = owner("felipe", null, passwordEncoder.encode("senha-antiga"));
        when(ownerUserRepository.findByUsernameIgnoreCase("felipe")).thenReturn(Optional.of(felipe));

        ApiException ex = assertThrows(
                ApiException.class,
                () -> service.resetPassword(new AuthDtos.ResetPasswordRequest("felipe", "errado", "nova-senha-ok")));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
        verify(ownerUserRepository, never()).save(any());
    }

    @Test
    void resetPassword_firstAccess_asksForSetup() {
        OwnerUser carol = owner("carol", "dona@esteticadeichmann.com.br", null);
        carol.setMustChangePassword(true);
        when(ownerUserRepository.findByUsernameIgnoreCase("carol")).thenReturn(Optional.of(carol));

        ApiException ex = assertThrows(
                ApiException.class,
                () -> service.resetPassword(
                        new AuthDtos.ResetPasswordRequest("carol", "carol-primeira-senha", "nova-senha-ok")));

        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    private static OwnerUser owner(String username, String email, String passwordHash) {
        OwnerUser owner = new OwnerUser();
        owner.setId(UUID.randomUUID());
        owner.setUsername(username);
        owner.setEmail(email);
        owner.setName(username);
        owner.setPasswordHash(passwordHash);
        owner.setMustChangePassword(false);
        return owner;
    }
}
