package ua.edu.ldubgd.support.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Locale;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "help_requests")
public class HelpRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Account family;

    @ManyToOne(fetch = FetchType.LAZY)
    private Account volunteer;

    private String title;
    private String searchTitle;
    private String description;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private RequestStatus status;

    private Instant createdAt;

    protected HelpRequest() {}

    public HelpRequest(Account family, String title, String description, Instant createdAt) {
        this.family = family;
        this.createdAt = createdAt;
        this.status = RequestStatus.PENDING;
        revise(title, description);
    }

    public void revise(String title, String description) {
        this.title = title;
        this.searchTitle = title.toLowerCase(Locale.ROOT);
        this.description = description;
    }

    public void review(RequestStatus result) {
        status = result;
    }

    public void assign(Account volunteer) {
        this.volunteer = volunteer;
        this.status = RequestStatus.IN_PROGRESS;
    }

    public void complete() {
        status = RequestStatus.COMPLETED;
    }

    public Long getId() { return id; }
    public Account getFamily() { return family; }
    public Account getVolunteer() { return volunteer; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public RequestStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
