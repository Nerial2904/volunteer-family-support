package ua.edu.ldubgd.support.service;

import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ua.edu.ldubgd.support.domain.Category;
import ua.edu.ldubgd.support.domain.Role;
import ua.edu.ldubgd.support.domain.SupplyItem;
import ua.edu.ldubgd.support.dto.CatalogDtos.CategoryView;
import ua.edu.ldubgd.support.dto.CatalogDtos.Input;
import ua.edu.ldubgd.support.dto.CatalogDtos.ItemView;
import ua.edu.ldubgd.support.repository.CategoryRepository;
import ua.edu.ldubgd.support.repository.RequestItemRepository;
import ua.edu.ldubgd.support.repository.SupplyItemRepository;

@Service
@Transactional(readOnly = true)
public class CatalogService {
    private final SupplyItemRepository supplies;
    private final CategoryRepository categories;
    private final RequestItemRepository requestItems;
    private final AccountService accounts;

    public CatalogService(SupplyItemRepository supplies, CategoryRepository categories,
                          RequestItemRepository requestItems, AccountService accounts) {
        this.supplies = supplies;
        this.categories = categories;
        this.requestItems = requestItems;
        this.accounts = accounts;
    }

    /** Lists catalog entries with their categories. */
    public List<ItemView> list() {
        return supplies.findAllByOrderByCategoryNameAscNameAsc().stream().map(this::view).toList();
    }

    /** Lists available civilian supply categories. */
    public List<CategoryView> categories() {
        return categories.findAllByOrderByNameAsc().stream().map(this::view).toList();
    }

    /** Retrieves a catalog entry or reports a missing resource. */
    public ItemView get(long id) {
        return view(find(id));
    }

    /** Creates a unique entry within its category. */
    @Transactional
    public ItemView create(String username, Input input) {
        accounts.requireRole(accounts.activeAccount(username), Role.COORDINATOR);
        Category category = category(input.categoryId());
        String name = input.name().strip();
        if (supplies.existsByCategoryIdAndNormalizedName(category.getId(), name.toLowerCase(Locale.ROOT))) {
            throw duplicate();
        }
        return view(supplies.saveAndFlush(new SupplyItem(category, name, input.unit().strip())));
    }

    /** Updates the name, category and unit of an existing entry. */
    @Transactional
    public ItemView update(String username, long id, Input input) {
        accounts.requireRole(accounts.activeAccount(username), Role.COORDINATOR);
        SupplyItem item = find(id);
        Category category = category(input.categoryId());
        String name = input.name().strip();
        if (supplies.existsByCategoryIdAndNormalizedNameAndIdNot(
                category.getId(), name.toLowerCase(Locale.ROOT), id)) {
            throw duplicate();
        }
        item.revise(category, name, input.unit().strip());
        supplies.flush();
        return view(item);
    }

    /** Deletes a catalog entry only if no request references it. */
    @Transactional
    public void delete(String username, long id) {
        accounts.requireRole(accounts.activeAccount(username), Role.COORDINATOR);
        SupplyItem item = find(id);
        if (requestItems.existsByItemId(id)) {
            throw SupportException.conflict("Цю позицію вже використовують у заявках.");
        }
        supplies.delete(item);
        supplies.flush();
    }

    SupplyItem find(long id) {
        return supplies.findById(id).orElseThrow(() -> SupportException.missing("Позицію не знайдено."));
    }

    private Category category(long id) {
        return categories.findById(id).orElseThrow(() -> SupportException.missing("Категорію не знайдено."));
    }

    private ItemView view(SupplyItem item) {
        return new ItemView(item.getId(), item.getName(), item.getUnit(), view(item.getCategory()));
    }

    private CategoryView view(Category category) {
        return new CategoryView(category.getId(), category.getName());
    }

    private SupportException duplicate() {
        return SupportException.conflict("Позиція з такою назвою вже є в цій категорії.");
    }
}
