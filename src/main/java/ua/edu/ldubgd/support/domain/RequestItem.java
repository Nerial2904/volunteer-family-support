package ua.edu.ldubgd.support.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "request_items")
public class RequestItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private HelpRequest request;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private SupplyItem item;

    private int quantity;

    protected RequestItem() {}

    public RequestItem(HelpRequest request, SupplyItem item, int quantity) {
        this.request = request;
        this.item = item;
        this.quantity = quantity;
    }

    public Long getId() { return id; }
    public SupplyItem getItem() { return item; }
    public int getQuantity() { return quantity; }
}
