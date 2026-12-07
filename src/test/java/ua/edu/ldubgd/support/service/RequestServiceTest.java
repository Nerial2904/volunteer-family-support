package ua.edu.ldubgd.support.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static ua.edu.ldubgd.support.domain.RequestStatus.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import ua.edu.ldubgd.support.domain.*;
import ua.edu.ldubgd.support.dto.RequestDtos.*;
import ua.edu.ldubgd.support.repository.HelpRequestRepository;
import ua.edu.ldubgd.support.repository.RequestEventRepository;
import ua.edu.ldubgd.support.repository.RequestItemRepository;

@ExtendWith(MockitoExtension.class)
class RequestServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");

    @Mock HelpRequestRepository requests;
    @Mock RequestItemRepository items;
    @Mock RequestEventRepository events;
    @Mock AccountService accounts;
    @Mock CatalogService catalog;

    private RequestService service;
    private final Account family = account(1L, "family", Role.FAMILY);
    private final Account coordinator = account(2L, "coordinator", Role.COORDINATOR);
    private final Account volunteer = account(3L, "volunteer", Role.VOLUNTEER);

    @BeforeEach
    void setUp() {
        service = new RequestService(requests, items, events, accounts, catalog, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createsPendingRequestWithItsFirstPositionAndHistory() {
        signIn(family);
        SupplyItem supply = new SupplyItem(null, "Плед", "шт.");
        when(catalog.find(9L)).thenReturn(supply);
        when(requests.save(any())).thenAnswer(invocation -> {
            HelpRequest stored = invocation.getArgument(0);
            assertThat(stored.getTitle()).isEqualTo("Теплий плед");
            assertThat(stored.getStatus()).isEqualTo(PENDING);
            ReflectionTestUtils.setField(stored, "id", 10L);
            return stored;
        });

        assertThat(service.create("family", new Create(" Теплий плед ", "Потрібен плед", 9L, 2))).isEqualTo(10L);

        verify(items).save(argThat(item -> item.getItem() == supply && item.getQuantity() == 2));
        verify(events).save(argThat(event -> event.getStatus() == PENDING && event.getOccurredAt().equals(NOW)));
    }

    @Test
    void refusesRejectionWithoutExplanation() {
        HelpRequest request = pending();
        signIn(coordinator);
        lock(request);

        assertProblem(() -> service.review("coordinator", 10L, new Review(ReviewDecision.REJECT, " ")),
                HttpStatus.BAD_REQUEST);
        assertThat(request.getStatus()).isEqualTo(PENDING);
        verifyNoInteractions(events);
    }

    @Test
    void recordsCoordinatorRejectionWithTrimmedExplanation() {
        HelpRequest request = pending();
        signIn(coordinator);
        lock(request);
        service.review("coordinator", 10L, new Review(ReviewDecision.REJECT, " Потрібне уточнення "));

        assertThat(request.getStatus()).isEqualTo(REJECTED);
        verify(events).save(argThat(event -> event.getActor() == coordinator
                && event.getNote().equals("Потрібне уточнення")));
    }

    @Test
    void blocksChangesAfterApproval() {
        HelpRequest request = pending();
        request.review(APPROVED);
        signIn(family);
        lock(request);

        assertProblem(() -> service.update("family", 10L, new Edit("Новий заголовок", "Новий опис")),
                HttpStatus.CONFLICT);
        assertThat(request.getTitle()).isEqualTo("Потрібен плед");
    }

    @Test
    void preventsADuplicatePositionInTheSameRequest() {
        signIn(family);
        lock(pending());
        when(items.existsByRequestIdAndItemId(10L, 9L)).thenReturn(true);

        assertProblem(() -> service.addItem("family", 10L, new ItemInput(9L, 2)), HttpStatus.CONFLICT);
        verify(items, never()).save(any());
    }

    @Test
    void preventsRemovalOfTheLastPosition() {
        HelpRequest request = pending();
        signIn(family);
        lock(request);
        when(items.findByRequestIdAndId(10L, 15L)).thenReturn(Optional.of(new RequestItem(request, null, 1)));
        when(items.countByRequestId(10L)).thenReturn(1L);

        assertProblem(() -> service.deleteItem("family", 10L, 15L), HttpStatus.CONFLICT);
        verify(items, never()).delete(any());
    }

    @Test
    void assignsAnApprovedRequestOnlyOnce() {
        HelpRequest request = pending();
        request.review(APPROVED);
        signIn(volunteer);
        lock(request);

        service.claim("volunteer", 10L);
        assertThat(request.getVolunteer()).isSameAs(volunteer);
        assertThat(request.getStatus()).isEqualTo(IN_PROGRESS);
        assertProblem(() -> service.claim("volunteer", 10L), HttpStatus.CONFLICT);
        verify(events).save(argThat(event -> event.getStatus() == IN_PROGRESS));
    }

    @Test
    void hidesAnAssignedRequestFromAnUnrelatedVolunteer() {
        HelpRequest request = pending();
        request.assign(volunteer);
        signIn(account(4L, "other", Role.VOLUNTEER));
        lock(request);

        assertProblem(() -> service.complete("other", 10L), HttpStatus.NOT_FOUND);
        assertThat(request.getStatus()).isEqualTo(IN_PROGRESS);
        verifyNoInteractions(events);
    }

    @Test
    void completesAnAssignedRequestAndRecordsWhoDidIt() {
        HelpRequest request = pending();
        request.assign(volunteer);
        signIn(volunteer);
        lock(request);
        service.complete("volunteer", 10L);

        assertThat(request.getStatus()).isEqualTo(COMPLETED);
        verify(events).save(argThat(event -> event.getStatus() == COMPLETED && event.getActor() == volunteer));
    }

    private void signIn(Account account) {
        when(accounts.activeAccount(account.getUsername())).thenReturn(account);
    }

    private void lock(HelpRequest request) {
        when(requests.findForUpdate(10L)).thenReturn(Optional.of(request));
    }

    private HelpRequest pending() {
        HelpRequest request = new HelpRequest(family, "Потрібен плед", "Побутова допомога", NOW);
        ReflectionTestUtils.setField(request, "id", 10L);
        return request;
    }

    private static Account account(long id, String username, Role role) {
        Account account = new Account(username, username, "unused", role);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }

    private static void assertProblem(ThrowingCallable action, HttpStatus status) {
        assertThatThrownBy(action).isInstanceOfSatisfying(SupportException.class,
                error -> assertThat(error.getStatus()).isEqualTo(status));
    }
}
