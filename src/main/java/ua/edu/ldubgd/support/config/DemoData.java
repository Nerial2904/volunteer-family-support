package ua.edu.ldubgd.support.config;

import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ua.edu.ldubgd.support.domain.Account;
import ua.edu.ldubgd.support.domain.Role;
import ua.edu.ldubgd.support.dto.RequestDtos.Create;
import ua.edu.ldubgd.support.dto.RequestDtos.Review;
import ua.edu.ldubgd.support.dto.RequestDtos.ReviewDecision;
import ua.edu.ldubgd.support.repository.AccountRepository;
import ua.edu.ldubgd.support.service.CatalogService;
import ua.edu.ldubgd.support.service.RequestService;

@Component
@Profile("dev")
public class DemoData implements ApplicationRunner {
    private final AccountRepository accounts;
    private final PasswordEncoder encoder;
    private final RequestService requests;
    private final CatalogService catalog;
    private final String password;

    public DemoData(AccountRepository accounts, PasswordEncoder encoder, RequestService requests,
                    CatalogService catalog, @Value("${app.demo-password}") String password) {
        this.accounts = accounts;
        this.encoder = encoder;
        this.requests = requests;
        this.catalog = catalog;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (password.isBlank()) {
            return;
        }
        if (password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("DEMO_PASSWORD must contain at least 12 characters and at most 72 bytes.");
        }

        boolean firstRun = accounts.findByUsername("family").isEmpty();
        prepareAccount("family", "Демонстраційна родина", Role.FAMILY);
        prepareAccount("coordinator", "Координатор", Role.COORDINATOR);
        prepareAccount("volunteer", "Волонтер", Role.VOLUNTEER);
        if (firstRun) {
            seedRequests();
        }
    }

    private void prepareAccount(String username, String name, Role role) {
        var existing = accounts.findByUsername(username);
        if (existing.isEmpty()) {
            accounts.save(new Account(username, name, encoder.encode(password), role));
        } else if (!encoder.matches(password, existing.get().getPasswordHash())) {
            existing.get().changePassword(encoder.encode(password));
        }
    }

    private void seedRequests() {
        Long school = itemId("Набір шкільного приладдя");
        Long hygiene = itemId("Набір засобів гігієни");
        Long blanket = itemId("Теплий плед");
        requests.create("family", new Create("Приладдя для навчання",
                "Потрібні два набори базового приладдя для домашнього навчання.", school, 2));
        long ready = requests.create("family", new Create("Набір повсякденної гігієни",
                "Потрібен набір базових засобів гігієни.", hygiene, 1));
        requests.review("coordinator", ready, new Review(ReviewDecision.APPROVE, null));
        long complete = requests.create("family", new Create("Теплий плед",
                "Потрібен один теплий плед для дому.", blanket, 1));
        requests.review("coordinator", complete, new Review(ReviewDecision.APPROVE, null));
        requests.claim("volunteer", complete);
        requests.complete("volunteer", complete);
    }

    private Long itemId(String name) {
        return catalog.list().stream().filter(item -> item.name().equals(name))
                .findFirst().orElseThrow().id();
    }
}
