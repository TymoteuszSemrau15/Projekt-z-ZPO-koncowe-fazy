package com.airline.service;

import com.airline.config.LoginAttemptService;
import com.airline.repository.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AppUserDetailsService implements UserDetailsService {

    private final AppUserRepository userRepository;
    private final LoginAttemptService loginAttemptService;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return userRepository.findByUsername(username)
                .map(user -> toUserDetails(user, !loginAttemptService.isLocked(username)))
                .orElseThrow(() -> new UsernameNotFoundException("Nie znaleziono użytkownika: " + username));
    }

    private UserDetails toUserDetails(com.airline.model.AppUser user, boolean accountNonLocked) {
        String cleanRole = user.getRole() == null ? "GOSC" : user.getRole().trim().toUpperCase();
        // Role w bazie są bez prefiksu ROLE_, Spring Security wymaga prefiksu
        String grantedRole = cleanRole.startsWith("ROLE_") ? cleanRole : "ROLE_" + cleanRole;
        return User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .authorities(List.of(new SimpleGrantedAuthority(grantedRole)))
                .accountLocked(!accountNonLocked)
                .disabled(!user.isEnabled())
                .build();
    }
}
