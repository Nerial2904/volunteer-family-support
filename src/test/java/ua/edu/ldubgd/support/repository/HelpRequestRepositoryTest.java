package ua.edu.ldubgd.support.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static ua.edu.ldubgd.support.domain.RequestStatus.*;

import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import ua.edu.ldubgd.support.domain.Account;
import ua.edu.ldubgd.support.domain.HelpRequest;
import ua.edu.ldubgd.support.domain.Role;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        // H2 2.4 otherwise retains the closed schema-creation session in enum CHECK expressions.
        "spring.datasource.url=jdbc:h2:mem:poruch-repository;OPTIMIZE_IN_LIST=FALSE;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class HelpRequestRepositoryTest {
    private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");
    private static final PageRequest FIRST_PAGE = PageRequest.of(0, 10, Sort.by("id"));

    @Autowired AccountRepository accounts;
    @Autowired HelpRequestRepository requests;

    private Account family;
    private Account volunteer;

    @BeforeEach
    void createRequests() {
        family = accounts.save(new Account("family-a", "Родина А", "test-only", Role.FAMILY));
        Account another = accounts.save(new Account("family-b", "Родина Б", "test-only", Role.FAMILY));
        volunteer = accounts.save(new Account("volunteer-a", "Волонтер А", "test-only", Role.VOLUNTEER));
        Account otherVolunteer = accounts.save(new Account("volunteer-b", "Волонтер Б", "test-only", Role.VOLUNTEER));

        requests.save(new HelpRequest(family, "Набір для навчання", "Опис", NOW));
        HelpRequest ready = new HelpRequest(family, "Теплий плед", "Опис", NOW.plusSeconds(1));
        ready.review(APPROVED);
        requests.save(ready);
        HelpRequest ownWork = new HelpRequest(another, "Шкільні матеріали", "Опис", NOW.plusSeconds(2));
        ownWork.assign(volunteer);
        requests.save(ownWork);
        HelpRequest otherWork = new HelpRequest(another, "Дитяча куртка", "Опис", NOW.plusSeconds(3));
        otherWork.assign(otherVolunteer);
        requests.saveAndFlush(otherWork);
    }

    @Test
    void paginatesOnlyTheFamilyRequests() {
        var page = requests.search(false, true, false, family.getId(), null, "%",
                PageRequest.of(0, 1, Sort.by("id")));
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getTotalPages()).isEqualTo(2);
        assertThat(page.getContent()).extracting(HelpRequest::getTitle).containsExactly("Набір для навчання");
    }

    @Test
    void filtersTheCoordinatorQueryByStatusAndNormalizedTitle() {
        var page = requests.search(true, false, false, family.getId(), APPROVED, "%плед%", FIRST_PAGE);
        assertThat(page.getContent()).extracting(HelpRequest::getTitle).containsExactly("Теплий плед");
    }

    @Test
    void countsOnlyApprovedAndAssignedRequestsForAVolunteer() {
        var counts = requests.countVisibleByStatus(false, false, true, volunteer.getId());
        assertThat(counts).extracting(HelpRequestRepository.StatusTotal::getStatus)
                .containsExactlyInAnyOrder(APPROVED, IN_PROGRESS);
        assertThat(counts).allMatch(count -> count.getTotal() == 1L);
        assertThat(requests.findRecentVisible(false, false, true, volunteer.getId(), PageRequest.of(0, 4)))
                .extracting(HelpRequest::getTitle).containsExactly("Шкільні матеріали", "Теплий плед");
    }

    @Test
    void loadsAnExistingRequestWithTheLockUsedForStatusChanges() {
        long id = requests.search(true, false, false, family.getId(), APPROVED, "%", FIRST_PAGE)
                .getContent().getFirst().getId();
        assertThat(requests.findForUpdate(id)).isPresent().get()
                .extracting(HelpRequest::getStatus).isEqualTo(APPROVED);
        assertThat(requests.findForUpdate(Long.MAX_VALUE)).isEmpty();
    }
}
