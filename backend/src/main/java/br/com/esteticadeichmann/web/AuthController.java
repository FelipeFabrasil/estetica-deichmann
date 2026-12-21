package br.com.esteticadeichmann.web;

import br.com.esteticadeichmann.security.OwnerUserDetails;
import br.com.esteticadeichmann.service.AuthService;
import br.com.esteticadeichmann.web.dto.AuthDtos;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthDtos.LoginResponse login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/status")
    public AuthDtos.AuthStatusResponse status(@RequestParam String username) {
        return authService.status(username);
    }

    @PostMapping("/setup-password")
    public AuthDtos.LoginResponse setupPassword(@Valid @RequestBody AuthDtos.SetupPasswordRequest request) {
        return authService.setupPassword(request);
    }

    @PostMapping("/forgot-password")
    public AuthDtos.ForgotPasswordResponse forgotPassword(@Valid @RequestBody AuthDtos.ForgotPasswordRequest request) {
        return authService.forgotPassword(request.username());
    }

    @PostMapping("/reset-password")
    public AuthDtos.LoginResponse resetPassword(@Valid @RequestBody AuthDtos.ResetPasswordRequest request) {
        return authService.resetPassword(request);
    }

    @GetMapping("/me")
    public AuthDtos.MeResponse me(@AuthenticationPrincipal OwnerUserDetails user) {
        return new AuthDtos.MeResponse(user.getId().toString(), user.getName(), user.getUsername());
    }
}
