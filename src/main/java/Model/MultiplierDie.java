package Model;

/**
 * The second die that some levels roll next to the step die (P-DIC-3).
 * Easy has none, Medium rolls the Boost die (1–3), Hard the UltraBoost die (1–6).
 */
public enum MultiplierDie {
    NONE("", 0),
    BOOST("Boost", 3),
    ULTRA_BOOST("UltraBoost", 6);

    private final String label;
    private final int faces;

    MultiplierDie(String label, int faces) {
        this.label = label;
        this.faces = faces;
    }

    public String label() {
        return label;
    }

    /** Number of faces: 3 for Boost, 6 for UltraBoost. */
    public int faces() {
        return faces;
    }
}
