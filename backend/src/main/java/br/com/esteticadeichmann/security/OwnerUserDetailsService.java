package br.com.esteticadeichmann.security;

import br.com.esteticadeichmann.repository.OwnerUserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class OwnerUserDetailsService implements UserDetailsService {

    private final OwnerUserRepository repository;

    public OwnerUserDetailsService(OwnerUserRepository repository) {
        this.repository = repository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        // Username first; email fallback keeps legacy JWTs (claim "email") working after migration.
        return repository
                .findByUsernameIgnoreCase(username)
                .or(() -> repository.findByEmailIgnoreCase(username))
                .map(OwnerUserDetails::new)
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));
    }
}
