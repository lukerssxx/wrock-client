package wrock.module;

/** Module groups; each becomes a ClickGUI panel. */
public enum Category {
    COMBAT("Combat"),
    MOVEMENT("Movement"),
    RENDER("Render"),
    WORLD("World"),
    PLAYER("Player"),
    MISC("Misc"),
    PERF("Performance"),
    /** Client UI modules (HUD, ClickGUI). Never cheats. */
    CLIENT("Client");

    private final String displayName;

    Category(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() { return displayName; }
}
