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
import ua.edu.ldubgd.support.dto.CatalogDtos.*;
import ua.edu.ldubgd.support.service.CatalogService;

@RestController
@RequestMapping(path = "/api/catalog", produces = APPLICATION_JSON_VALUE)
@Tag(name = "Каталог", description = "Побутові речі, одиниці вимірювання та категорії")
public class CatalogApi {
    private final CatalogService catalog;

    public CatalogApi(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/categories")
    @Operation(summary = "Переглянути категорії")
    public List<CategoryView> categories() {
        return catalog.categories();
    }

    @GetMapping("/items")
    @Operation(summary = "Переглянути каталог")
    public List<ItemView> list() {
        return catalog.list();
    }

    @GetMapping("/items/{id}")
    @Operation(summary = "Отримати позицію каталогу")
    public ItemView get(@PathVariable long id) {
        return catalog.get(id);
    }

    @PostMapping(path = "/items", consumes = APPLICATION_JSON_VALUE)
    @Operation(summary = "Додати позицію до каталогу", description = "Доступно координатору.")
    @ApiResponse(responseCode = "201", description = "Позицію додано")
    public ResponseEntity<ItemView> create(@Valid @RequestBody Input form, Principal principal) {
        ItemView item = catalog.create(principal.getName(), form);
        URI url = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}").buildAndExpand(item.id()).toUri();
        return ResponseEntity.created(url).body(item);
    }

    @PutMapping(path = "/items/{id}", consumes = APPLICATION_JSON_VALUE)
    @Operation(summary = "Оновити позицію каталогу", description = "Доступно координатору.")
    public ItemView update(@PathVariable long id, @Valid @RequestBody Input form, Principal principal) {
        return catalog.update(principal.getName(), id, form);
    }

    @DeleteMapping("/items/{id}")
    @Operation(summary = "Вилучити позицію, якої немає в заявках", description = "Доступно координатору.")
    @ApiResponse(responseCode = "204", description = "Позицію вилучено")
    public ResponseEntity<Void> delete(@PathVariable long id, Principal principal) {
        catalog.delete(principal.getName(), id);
        return ResponseEntity.noContent().build();
    }
}
