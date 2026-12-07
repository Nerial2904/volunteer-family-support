package ua.edu.ldubgd.support.domain;

import jakarta.persistence.*;
import java.util.Locale;

@Entity
@Table(name = "supply_items")
public class SupplyItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Category category;

    private String name;
    private String normalizedName;
    private String unit;

    protected SupplyItem() {}

    public SupplyItem(Category category, String name, String unit) {
        revise(category, name, unit);
    }

    public void revise(Category category, String name, String unit) {
        this.category = category;
        this.name = name;
        this.normalizedName = name.toLowerCase(Locale.ROOT);
        this.unit = unit;
    }

    public Long getId() { return id; }
    public Category getCategory() { return category; }
    public String getName() { return name; }
    public String getUnit() { return unit; }
}
