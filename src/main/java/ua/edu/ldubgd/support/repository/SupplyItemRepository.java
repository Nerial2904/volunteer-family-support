package ua.edu.ldubgd.support.repository;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.ldubgd.support.domain.SupplyItem;

public interface SupplyItemRepository extends JpaRepository<SupplyItem, Long> {
    @EntityGraph(attributePaths = "category")
    List<SupplyItem> findAllByOrderByCategoryNameAscNameAsc();

    boolean existsByCategoryIdAndNormalizedName(Long categoryId, String name);
    boolean existsByCategoryIdAndNormalizedNameAndIdNot(Long categoryId, String name, Long id);
}
