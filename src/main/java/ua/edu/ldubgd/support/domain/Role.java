package ua.edu.ldubgd.support.domain;

public enum Role {
    FAMILY("Родина"),
    COORDINATOR("Координатор"),
    VOLUNTEER("Волонтер");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
