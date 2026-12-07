package ua.edu.ldubgd.support.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import ua.edu.ldubgd.support.domain.HelpRequest;
import ua.edu.ldubgd.support.domain.RequestStatus;

public interface HelpRequestRepository extends JpaRepository<HelpRequest, Long> {
    String VISIBLE = """
            (:coordinator = true
                    or (:family = true and r.family.id = :accountId)
                    or (:volunteer = true and
                        (r.status = ua.edu.ldubgd.support.domain.RequestStatus.APPROVED
                            or r.volunteer.id = :accountId)))
            """;

    @Query("select r from HelpRequest r where " + VISIBLE + """
              and (:status is null or r.status = :status)
              and r.searchTitle like :pattern escape '!'
            """)
    Page<HelpRequest> search(boolean coordinator, boolean family, boolean volunteer, Long accountId,
                             RequestStatus status, String pattern, Pageable pageable);

    @Query("select r.status as status, count(r) as total from HelpRequest r where " + VISIBLE + "group by r.status")
    List<StatusTotal> countVisibleByStatus(boolean coordinator, boolean family, boolean volunteer, Long accountId);

    @Query("select r from HelpRequest r where " + VISIBLE + "order by r.createdAt desc, r.id desc")
    List<HelpRequest> findRecentVisible(boolean coordinator, boolean family, boolean volunteer, Long accountId,
                                        Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from HelpRequest r where r.id = :id")
    Optional<HelpRequest> findForUpdate(long id);

    boolean existsByFamilyId(Long familyId);

    interface StatusTotal {
        RequestStatus getStatus();
        long getTotal();
    }
}
