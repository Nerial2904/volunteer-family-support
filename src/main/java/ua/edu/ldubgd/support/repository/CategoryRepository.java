package ua.edu.ldubgd.support.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ua.edu.ldubgd.support.domain.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findAllByOrderByNameAsc();
}
