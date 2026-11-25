package br.com.esteticadeichmann.security;

import br.com.esteticadeichmann.domain.OwnerUser;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class OwnerUserDetails implements UserDetails {

    private final UUID id;
    private final String username;
    private final String passwordHash;
    private final String name;

    public OwnerUserDetails(OwnerUser user) {
        this.id = user.getId();
        this.username = user.getUsername();
        // Never null for Spring Security matching; empty hash cannot match a real password.
        this.passwordHash = user.getPasswordHash() != null ? user.getPasswordHash() : "";
        this.name = user.getName();
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_OWNER"));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
