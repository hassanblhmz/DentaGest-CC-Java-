package ma.emsi.dentagest.model;

/** Sexe d'un patient. Le code d'une lettre est celui stocké en base. */
public enum Sexe {

    MASCULIN("M", "Masculin"),
    FEMININ("F", "Féminin");

    private final String code;
    private final String libelle;

    Sexe(String code, String libelle) {
        this.code = code;
        this.libelle = libelle;
    }

    /** Code stocké en base : « M » ou « F ». */
    public String getCode() {
        return code;
    }

    public String getLibelle() {
        return libelle;
    }

    /** Retrouve le sexe à partir du code lu en base. */
    public static Sexe depuisCode(String code) {
        for (Sexe sexe : values()) {
            if (sexe.code.equalsIgnoreCase(code)) {
                return sexe;
            }
        }
        throw new IllegalArgumentException("Code de sexe inconnu : " + code);
    }

    @Override
    public String toString() {
        return libelle;
    }
}
