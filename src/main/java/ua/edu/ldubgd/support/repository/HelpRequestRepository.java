package ua.edu.ldubgd.support.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import ua.edu.ldubgd.support.domain.HelpRequest;
import ua.edu.ldubgd.support.domain.RequestStatus;

public interface HelpRequestRepository extends JpaRepository<HelpRequest, Long> {
    @Query("""
            select r from HelpRequest r
            where (:coordinator = true
                    or (:family = true and r.family.id = :accountId)
                    or (:volunteer = true and
                        (r.status = ua.edu.ldubgd.support.domain.RequestStatus.APPROVED
                            or r.volunteer.id = :accountId)))
              and (:status is null or r.status = :status)
              and r.searchTitle like :pattern escape '!'
            """)
    Page<HelpRequest> search(boolean coordinator, boolean family, boolean volunteer, Long accountId,
                             RequestStatus status, String pattern, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from HelpRequest r where r.id = :id")
    Optional<HelpRequest> findForUpdate(long id);

    boolean existsByFamilyId(Long familyId);
}
