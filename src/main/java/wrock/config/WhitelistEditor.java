package wrock.config;

import wrock.core.SafetyGate;

import java.util.ArrayList;
import java.util.List;

/**
 * Edits {@code safety.json} from the {@code .whitelist} command: updates the gate immediately and
 * saves the file asynchronously. Entries are stored normalized ({@code host:port}).
 *
 * <p>Removing the server you're on locks it on the next gate refresh (start of the next tick),
 * which force-disables every cheat module.</p>
 */
public final class WhitelistEditor {
    private final SafetyGate gate;
    private final ConfigManager writer;
    private SafetyConfig config;

    public WhitelistEditor(SafetyConfig config, SafetyGate gate, ConfigManager writer) {
        this.config = config;
        this.gate = gate;
        this.writer = writer;
    }

    /** @return normalized whitelist entries */
    public List<String> entries() {
        return List.copyOf(gate.whitelist());
    }

    /**
     * @return the normalized entry that was added, or null if the address is invalid or already listed
     */
    public String add(String address) {
        String n = SafetyGate.normalizeAddress(address);
        if (n == null || gate.whitelist().contains(n)) {
            return null;
        }
        List<String> next = new ArrayList<>(gate.whitelist());
        next.add(n);
        commit(next);
        return n;
    }

    /** @return whether an entry was removed */
    public boolean remove(String address) {
        String n = SafetyGate.normalizeAddress(address);
        if (n == null || !gate.whitelist().contains(n)) {
            return false;
        }
        List<String> next = new ArrayList<>(gate.whitelist());
        next.remove(n);
        commit(next);
        return true;
    }

    private void commit(List<String> entries) {
        config = config.withWhitelist(entries);
        gate.setWhitelist(entries);
        writer.writeAsync(config.file(), config.toJson());
    }
}
