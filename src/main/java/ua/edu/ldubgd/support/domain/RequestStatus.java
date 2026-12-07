package ua.edu.ldubgd.support.domain;

public enum RequestStatus {
    PENDING("На перевірці", "pending"),
    APPROVED("Очікує волонтера", "approved"),
    REJECTED("Відхилено", "rejected"),
    IN_PROGRESS("У роботі", "progress"),
    COMPLETED("Виконано", "completed");

    private final String label;
    private final String style;

    RequestStatus(String label, String style) {
        this.label = label;
        this.style = style;
    }

    public String getLabel() {
        return label;
    }

    public String getStyle() {
        return style;
    }
}
