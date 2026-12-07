package ua.edu.ldubgd.support.api;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.security.Principal;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ua.edu.ldubgd.support.domain.RequestStatus;
import ua.edu.ldubgd.support.dto.RequestDtos.*;
import ua.edu.ldubgd.support.service.RequestService;

@RestController
@RequestMapping(path = "/api/requests", produces = APPLICATION_JSON_VALUE)
@Tag(name = "Заявки", description = "Заявки родин, потрібні речі та переходи між статусами")
public class RequestApi {
    private final RequestService requests;

    public RequestApi(RequestService requests) {
        this.requests = requests;
    }

    @GetMapping
    @Operation(summary = "Знайти доступні заявки", description = "Номер сторінки починається з нуля.")
    public SearchResult list(@RequestParam(defaultValue = "") String q,
                             @RequestParam(required = false) RequestStatus status,
                             @RequestParam(defaultValue = "0") int page, Principal principal) {
        return SearchResult.from(requests.list(principal.getName(), status, q, page));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Отримати заявку з позиціями та історією")
    public Detail get(@PathVariable long id, Principal principal) {
        return requests.get(principal.getName(), id);
    }

    @PostMapping(consumes = APPLICATION_JSON_VALUE)
    @Operation(summary = "Подати заявку з першою позицією", description = "Доступно родині.")
    @ApiResponse(responseCode = "201", description = "Заявку подано. Заголовок Location містить її URI.")
    public ResponseEntity<Void> create(@Valid @RequestBody Create form, Principal principal) {
        long id = requests.create(principal.getName(), form);
        return ResponseEntity.created(location(id)).build();
    }

    @PutMapping(path = "/{id}", consumes = APPLICATION_JSON_VALUE)
    @Operation(summary = "Оновити назву й опис власної заявки на перевірці")
    @ApiResponse(responseCode = "204", description = "Зміни збережено")
    public ResponseEntity<Void> update(@PathVariable long id, @Valid @RequestBody Edit form, Principal principal) {
        requests.update(principal.getName(), id, form);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Відкликати власну заявку на перевірці")
    @ApiResponse(responseCode = "204", description = "Заявку відкликано")
    public ResponseEntity<Void> delete(@PathVariable long id, Principal principal) {
        requests.delete(principal.getName(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/items")
    @Operation(summary = "Переглянути перелік позицій у заявці")
    public List<Item> items(@PathVariable long id, Principal principal) {
        return requests.items(principal.getName(), id);
    }

    @GetMapping("/{id}/items/{positionId}")
    @Operation(summary = "Отримати позицію в межах заявки")
    public Item getItem(@PathVariable long id, @PathVariable long positionId, Principal principal) {
        return requests.item(principal.getName(), id, positionId);
    }

    @PostMapping(path = "/{id}/items", consumes = APPLICATION_JSON_VALUE)
    @Operation(summary = "Додати позицію до власної заявки на перевірці")
    @ApiResponse(responseCode = "201", description = "Позицію додано")
    public ResponseEntity<Item> addItem(@PathVariable long id, @Valid @RequestBody ItemInput input, Principal principal) {
        Item item = requests.addItem(principal.getName(), id, input);
        return ResponseEntity.created(location(item.id())).body(item);
    }

    @DeleteMapping("/{id}/items/{positionId}")
    @Operation(summary = "Вилучити позицію з власної заявки на перевірці")
    @ApiResponse(responseCode = "204", description = "Позицію вилучено")
    public ResponseEntity<Void> deleteItem(@PathVariable long id, @PathVariable long positionId, Principal principal) {
        requests.deleteItem(principal.getName(), id, positionId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping(path = "/{id}/review", consumes = APPLICATION_JSON_VALUE)
    @Operation(summary = "Погодити або відхилити заявку", description = "Доступно координатору. Відхилення потребує пояснення.")
    @ApiResponse(responseCode = "204", description = "Рішення збережено")
    public ResponseEntity<Void> review(@PathVariable long id, @Valid @RequestBody Review review, Principal principal) {
        requests.review(principal.getName(), id, review);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/assignment")
    @Operation(summary = "Взяти погоджену заявку в роботу")
    @ApiResponse(responseCode = "204", description = "Волонтера призначено")
    public ResponseEntity<Void> claim(@PathVariable long id, Principal principal) {
        requests.claim(principal.getName(), id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/completion")
    @Operation(summary = "Позначити заявку виконаною", description = "Доступно призначеному волонтеру.")
    @ApiResponse(responseCode = "204", description = "Виконання зафіксовано")
    public ResponseEntity<Void> complete(@PathVariable long id, Principal principal) {
        requests.complete(principal.getName(), id);
        return ResponseEntity.noContent().build();
    }

    private URI location(long id) {
        return ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}").buildAndExpand(id).toUri();
    }
}
