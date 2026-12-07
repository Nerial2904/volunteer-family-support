package ua.edu.ldubgd.support.dto;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import ua.edu.ldubgd.support.domain.RequestStatus;

public final class RequestDtos {
    private RequestDtos() {}

    public record Create(
            @NotBlank(message = "Введіть назву заявки.")
            @Size(max = 100, message = "Максимум 100 символів.") String title,
            @NotBlank(message = "Опишіть, яка допомога потрібна.")
            @Size(max = 600, message = "Максимум 600 символів.") String description,
            @NotNull(message = "Вкажіть позицію.") @Positive Long itemId,
            @NotNull(message = "Вкажіть кількість.")
            @Min(value = 1, message = "Мінімум 1.") @Max(value = 100, message = "Максимум 100.") Integer quantity) {
        public ItemInput firstItem() {
            return new ItemInput(itemId, quantity);
        }
    }

    public record Edit(
            @NotBlank(message = "Введіть назву заявки.")
            @Size(max = 100, message = "Максимум 100 символів.") String title,
            @NotBlank(message = "Опишіть, яка допомога потрібна.")
            @Size(max = 600, message = "Максимум 600 символів.") String description) {}

    public record ItemInput(
            @NotNull(message = "Вкажіть позицію.") @Positive Long itemId,
            @NotNull(message = "Вкажіть кількість.")
            @Min(value = 1, message = "Мінімум 1.") @Max(value = 100, message = "Максимум 100.") Integer quantity) {}

    public enum ReviewDecision { APPROVE, REJECT }

    public record Review(
            @NotNull(message = "Оберіть рішення.") ReviewDecision decision,
            @Size(max = 300, message = "Максимум 300 символів.") String note) {}

    public record Summary(long id, String title, RequestStatus status, Instant createdAt) {}

    public record StatusCount(RequestStatus status, long count) {}

    public record Dashboard(List<StatusCount> counts, List<Summary> recent, long total) {}

    public record Item(long id, long itemId, String name, String unit, int quantity) {}

    public record Event(RequestStatus status, String actorRole, String note, Instant occurredAt) {}

    public record Actions(boolean edit, boolean review, boolean claim, boolean complete) {}

    public record Detail(long id, String title, String description, RequestStatus status, Instant createdAt,
                         List<Item> items, List<Event> history, Actions actions) {}

    public record SearchResult(List<Summary> items, int page, int size, long total, int totalPages) {
        public static SearchResult from(Page<Summary> result) {
            return new SearchResult(result.getContent(), result.getNumber(), result.getSize(),
                    result.getTotalElements(), result.getTotalPages());
        }
    }
}
