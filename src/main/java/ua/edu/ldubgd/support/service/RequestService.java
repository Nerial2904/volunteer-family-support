package ua.edu.ldubgd.support.service;

import static ua.edu.ldubgd.support.domain.RequestStatus.*;

import java.time.Clock;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.edu.ldubgd.support.domain.Account;
import ua.edu.ldubgd.support.domain.HelpRequest;
import ua.edu.ldubgd.support.domain.RequestEvent;
import ua.edu.ldubgd.support.domain.RequestItem;
import ua.edu.ldubgd.support.domain.RequestStatus;
import ua.edu.ldubgd.support.domain.Role;
import ua.edu.ldubgd.support.dto.RequestDtos.*;
import ua.edu.ldubgd.support.repository.HelpRequestRepository;
import ua.edu.ldubgd.support.repository.RequestEventRepository;
import ua.edu.ldubgd.support.repository.RequestItemRepository;

@Service
@Transactional(readOnly = true)
public class RequestService {
    private static final Logger log = LoggerFactory.getLogger(RequestService.class);
    private static final int PAGE_SIZE = 8;

    private final HelpRequestRepository requests;
    private final RequestItemRepository items;
    private final RequestEventRepository events;
    private final AccountService accounts;
    private final CatalogService catalog;
    private final Clock clock;

    public RequestService(HelpRequestRepository requests, RequestItemRepository items, RequestEventRepository events,
                          AccountService accounts, CatalogService catalog, Clock clock) {
        this.requests = requests;
        this.items = items;
        this.events = events;
        this.accounts = accounts;
        this.catalog = catalog;
        this.clock = clock;
    }

    /** Searches and paginates only the requests visible to the signed-in account. */
    public Page<Summary> list(String username, RequestStatus status, String query, int page) {
        if (page < 0 || page > 100_000 || query.length() > 100) {
            throw SupportException.invalid("Некоректний номер сторінки або надто довгий запит пошуку.");
        }
        Account actor = accounts.activeAccount(username);
        String pattern = "%" + query.strip().toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        PageRequest pageable = PageRequest.of(page, PAGE_SIZE, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Role role = actor.getRole();
        return requests.search(role == Role.COORDINATOR, role == Role.FAMILY, role == Role.VOLUNTEER,
                actor.getId(), status, pattern, pageable).map(this::summary);
    }

    /** Presents recent requests and status totals within the account's existing access rules. */
    public Dashboard dashboard(String username) {
        Account actor = accounts.activeAccount(username);
        boolean coordinator = actor.getRole() == Role.COORDINATOR;
        boolean family = actor.getRole() == Role.FAMILY;
        boolean volunteer = actor.getRole() == Role.VOLUNTEER;
        var counts = new EnumMap<RequestStatus, Long>(RequestStatus.class);
        requests.countVisibleByStatus(coordinator, family, volunteer, actor.getId())
                .forEach(row -> counts.put(row.getStatus(), row.getTotal()));
        List<StatusCount> cards = Arrays.stream(RequestStatus.values())
                .filter(status -> !volunteer || status == APPROVED || status == IN_PROGRESS || status == COMPLETED)
                .map(status -> new StatusCount(status, counts.getOrDefault(status, 0L)))
                .toList();
        List<Summary> recent = requests.findRecentVisible(
                coordinator, family, volunteer, actor.getId(), PageRequest.of(0, 4))
                .stream().map(this::summary).toList();
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        return new Dashboard(cards, recent, total);
    }

    /** Loads the request, its positions and its history after checking visibility. */
    public Detail get(String username, long id) {
        Account actor = accounts.activeAccount(username);
        HelpRequest request = find(id);
        requireVisible(actor, request);
        return detail(actor, request);
    }

    /** Creates a pending request with its first catalog position and a history event. */
    @Transactional
    public long create(String username, Create input) {
        Account actor = accounts.activeAccount(username);
        accounts.requireRole(actor, Role.FAMILY);
        HelpRequest request = requests.save(new HelpRequest(
                actor, input.title().strip(), input.description().strip(), clock.instant()));
        saveItem(request, input.firstItem());
        record(request, actor, null);
        return request.getId();
    }

    /** Allows a family to edit its own request while it awaits review. */
    @Transactional
    public void update(String username, long id, Edit input) {
        Account actor = accounts.activeAccount(username);
        HelpRequest request = lock(id);
        requireEditable(actor, request);
        request.revise(input.title().strip(), input.description().strip());
    }

    /** Allows a family to withdraw its own request before it is reviewed. */
    @Transactional
    public void delete(String username, long id) {
        Account actor = accounts.activeAccount(username);
        HelpRequest request = lock(id);
        requireEditable(actor, request);
        requests.delete(request);
    }

    /** Returns the positions of a request the current account may see. */
    public List<Item> items(String username, long id) {
        requireVisible(accounts.activeAccount(username), find(id));
        return itemViews(id);
    }

    /** Loads one position within the requested parent after checking access. */
    public Item item(String username, long id, long itemId) {
        requireVisible(accounts.activeAccount(username), find(id));
        return itemView(findPosition(id, itemId));
    }

    /** Adds a distinct catalog position to a pending request. */
    @Transactional
    public Item addItem(String username, long id, ItemInput input) {
        Account actor = accounts.activeAccount(username);
        HelpRequest request = lock(id);
        requireEditable(actor, request);
        if (items.existsByRequestIdAndItemId(id, input.itemId())) {
            throw SupportException.conflict("Цю позицію вже додано до заявки.");
        }
        return itemView(saveItem(request, input));
    }

    /** Removes a position while retaining at least one position in the request. */
    @Transactional
    public void deleteItem(String username, long id, long itemId) {
        Account actor = accounts.activeAccount(username);
        HelpRequest request = lock(id);
        requireEditable(actor, request);
        RequestItem item = findPosition(id, itemId);
        if (items.countByRequestId(id) == 1) {
            throw SupportException.conflict("У заявці має залишитися принаймні одна позиція.");
        }
        items.delete(item);
    }

    /** Accepts a coordinator's decision. Rejection requires an explanation. */
    @Transactional
    public void review(String username, long id, Review review) {
        Account actor = accounts.activeAccount(username);
        accounts.requireRole(actor, Role.COORDINATOR);
        HelpRequest request = lock(id);
        requireStatus(request, PENDING, "Рішення за цією заявкою вже прийнято.");
        String note = review.note() == null ? "" : review.note().strip();
        if (review.decision() == ReviewDecision.REJECT && note.isEmpty()) {
            throw SupportException.invalid("Для відхилення вкажіть причину.");
        }
        RequestStatus result = review.decision() == ReviewDecision.APPROVE ? APPROVED : REJECTED;
        request.review(result);
        record(request, actor, note.isEmpty() ? null : note);
    }

    /** Assigns an approved request to exactly one volunteer under a database row lock. */
    @Transactional
    public void claim(String username, long id) {
        Account actor = accounts.activeAccount(username);
        accounts.requireRole(actor, Role.VOLUNTEER);
        HelpRequest request = lock(id);
        if (request.getStatus() == PENDING || request.getStatus() == REJECTED) {
            throw SupportException.missing("Заявку не знайдено.");
        }
        requireStatus(request, APPROVED, "Цю заявку вже взяв у роботу інший волонтер або її виконано.");
        request.assign(actor);
        record(request, actor, null);
    }

    /** Marks a request complete only when the assigned volunteer performs the action. */
    @Transactional
    public void complete(String username, long id) {
        Account actor = accounts.activeAccount(username);
        accounts.requireRole(actor, Role.VOLUNTEER);
        HelpRequest request = lock(id);
        requireVisible(actor, request);
        if (!assignedTo(request, actor)) {
            throw new AccessDeniedException("Завершити заявку може призначений волонтер.");
        }
        requireStatus(request, IN_PROGRESS, "Завершити можна лише заявку в роботі.");
        request.complete();
        record(request, actor, null);
    }

    private HelpRequest find(long id) {
        return requests.findById(id).orElseThrow(() -> SupportException.missing("Заявку не знайдено."));
    }

    private HelpRequest lock(long id) {
        return requests.findForUpdate(id).orElseThrow(() -> SupportException.missing("Заявку не знайдено."));
    }

    private RequestItem findPosition(long id, long itemId) {
        return items.findByRequestIdAndId(id, itemId)
                .orElseThrow(() -> SupportException.missing("Позицію в цій заявці не знайдено."));
    }

    private RequestItem saveItem(HelpRequest request, ItemInput input) {
        return items.save(new RequestItem(request, catalog.find(input.itemId()), input.quantity()));
    }

    private void record(HelpRequest request, Account actor, String note) {
        events.save(new RequestEvent(request, actor, note, clock.instant()));
        log.info("Request {} transitioned to {}", request.getId(), request.getStatus());
    }

    private void requireEditable(Account actor, HelpRequest request) {
        accounts.requireRole(actor, Role.FAMILY);
        requireVisible(actor, request);
        requireStatus(request, PENDING, "Зміни доступні лише до перевірки заявки.");
    }

    private void requireVisible(Account actor, HelpRequest request) {
        boolean visible = switch (actor.getRole()) {
            case COORDINATOR -> true;
            case FAMILY -> owns(request, actor);
            case VOLUNTEER -> request.getStatus() == APPROVED || assignedTo(request, actor);
        };
        if (!visible) {
            throw SupportException.missing("Заявку не знайдено.");
        }
    }

    private void requireStatus(HelpRequest request, RequestStatus status, String message) {
        if (request.getStatus() != status) {
            throw SupportException.conflict(message);
        }
    }

    private boolean owns(HelpRequest request, Account actor) {
        return Objects.equals(request.getFamily().getId(), actor.getId());
    }

    private boolean assignedTo(HelpRequest request, Account actor) {
        return request.getVolunteer() != null && Objects.equals(request.getVolunteer().getId(), actor.getId());
    }

    private Summary summary(HelpRequest request) {
        return new Summary(request.getId(), request.getTitle(), request.getStatus(), request.getCreatedAt());
    }

    private Item itemView(RequestItem position) {
        return new Item(position.getId(), position.getItem().getId(), position.getItem().getName(),
                position.getItem().getUnit(), position.getQuantity());
    }

    private List<Item> itemViews(long id) {
        return items.findByRequestIdOrderByIdAsc(id).stream().map(this::itemView).toList();
    }

    private Event eventView(RequestEvent event, Account viewer) {
        // Review notes are visible to the requesting family and coordinators.
        String note = viewer.getRole() == Role.VOLUNTEER ? null : event.getNote();
        return new Event(event.getStatus(), event.getActor().getRole().getLabel(), note, event.getOccurredAt());
    }

    private Detail detail(Account actor, HelpRequest request) {
        long id = request.getId();
        RequestStatus status = request.getStatus();
        Role role = actor.getRole();
        Actions actions = new Actions(
                role == Role.FAMILY && status == PENDING,
                role == Role.COORDINATOR && status == PENDING,
                role == Role.VOLUNTEER && status == APPROVED,
                role == Role.VOLUNTEER && status == IN_PROGRESS && assignedTo(request, actor));
        List<Event> history = events.findByRequestIdOrderByOccurredAtDescIdDesc(id)
                .stream().map(event -> eventView(event, actor)).toList();
        return new Detail(id, request.getTitle(), request.getDescription(), status, request.getCreatedAt(),
                itemViews(id), history, actions);
    }
}
