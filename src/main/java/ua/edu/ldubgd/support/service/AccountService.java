package ua.edu.ldubgd.support.service;

import java.util.Locale;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import ua.edu.ldubgd.support.domain.Account;
import ua.edu.ldubgd.support.domain.Role;
import ua.edu.ldubgd.support.repository.AccountRepository;

@Service
public class AccountService implements UserDetailsService {
    private final AccountRepository accounts;

    public AccountService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    /** Loads a BCrypt hash and the account's single authority for Spring Security. */
    @Override
    public UserDetails loadUserByUsername(String username) {
        Account account = accounts.findByUsername(username.strip().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new UsernameNotFoundException("Обліковий запис не знайдено."));
        return User.withUsername(account.getUsername())
                .password(account.getPasswordHash())
                .roles(account.getRole().name())
                .disabled(!account.isEnabled())
                .build();
    }

    /** Resolves an active account for a service operation. */
    public Account activeAccount(String username) {
        return accounts.findByUsername(username).filter(Account::isEnabled)
                .orElseThrow(() -> new AccessDeniedException("Обліковий запис недоступний."));
    }

    /** Enforces the role required for a particular operation. */
    public void requireRole(Account account, Role role) {
        if (account.getRole() != role) {
            throw new AccessDeniedException("Ця дія недоступна для вашої ролі.");
        }
    }
}
