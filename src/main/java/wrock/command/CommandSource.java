package wrock.command;

/** Where command output goes. In game: the local chat (never sent to the server). */
public interface CommandSource {
    void info(String message);

    void success(String message);

    void error(String message);
}
