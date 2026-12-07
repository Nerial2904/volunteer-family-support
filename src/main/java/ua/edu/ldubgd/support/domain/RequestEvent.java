package ua.edu.ldubgd.support.domain;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "request_events")
public class RequestEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private HelpRequest request;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Account actor;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private RequestStatus status;

    private String note;
    private Instant occurredAt;

    protected RequestEvent() {}

    public RequestEvent(HelpRequest request, Account actor, String note, Instant occurredAt) {
        this.request = request;
        this.actor = actor;
        this.status = request.getStatus();
        this.note = note;
        this.occurredAt = occurredAt;
    }

    public Account getActor() { return actor; }
    public RequestStatus getStatus() { return status; }
    public String getNote() { return note; }
    public Instant getOccurredAt() { return occurredAt; }
}
