package ua.edu.ldubgd.support.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.ldubgd.support.domain.RequestItem;

public interface RequestItemRepository extends JpaRepository<RequestItem, Long> {
    @EntityGraph(attributePaths = "item")
    List<RequestItem> findByRequestIdOrderByIdAsc(Long requestId);

    @EntityGraph(attributePaths = "item")
    Optional<RequestItem> findByRequestIdAndId(Long requestId, Long id);

    boolean existsByRequestIdAndItemId(Long requestId, Long itemId);
    long countByRequestId(Long requestId);
    boolean existsByItemId(Long itemId);
}
