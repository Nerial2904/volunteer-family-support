package ua.edu.ldubgd.support.repository;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.ldubgd.support.domain.RequestEvent;

public interface RequestEventRepository extends JpaRepository<RequestEvent, Long> {
    @EntityGraph(attributePaths = "actor")
    List<RequestEvent> findByRequestIdOrderByOccurredAtDescIdDesc(Long requestId);
}
