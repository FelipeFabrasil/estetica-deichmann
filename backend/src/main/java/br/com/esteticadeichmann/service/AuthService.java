package br.com.esteticadeichmann.service;

import br.com.esteticadeichmann.security.JwtService;
import br.com.esteticadeichmann.security.OwnerUserDetails;
import br.com.esteticadeichmann.web.dto.AuthDtos;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(AuthenticationManager authenticationManager, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    public AuthDtos.LoginResponse login(AuthDtos.LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.password()));
        OwnerUserDetails user = (OwnerUserDetails) auth.getPrincipal();
        String token = jwtService.generateToken(user.getId(), user.getUsername(), user.getName());
        return new AuthDtos.LoginResponse(token, user.getName(), user.getUsername());
    }
}
