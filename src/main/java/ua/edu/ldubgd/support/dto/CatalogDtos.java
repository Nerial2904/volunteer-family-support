package ua.edu.ldubgd.support.dto;

import jakarta.validation.constraints.*;

public final class CatalogDtos {
    private CatalogDtos() {}

    public record Input(
            @NotNull(message = "Оберіть категорію.") @Positive Long categoryId,
            @NotBlank(message = "Введіть назву позиції.")
            @Size(max = 100, message = "Максимум 100 символів.") String name,
            @NotBlank(message = "Введіть одиницю вимірювання.")
            @Size(max = 30, message = "Максимум 30 символів.") String unit) {}

    public record CategoryView(long id, String name) {}

    public record ItemView(long id, String name, String unit, CategoryView category) {}
}
