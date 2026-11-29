package wrock.setting;

import com.google.gson.JsonElement;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

/**
 * A typed, observable, serializable module option.
 *
 * <p>Every write goes through {@link #sanitize}, so a setting never holds a value it can't
 * represent (a slider never goes outside its range, an enum is never null). Change listeners run
 * only when the sanitized value actually differs. Serialization uses Gson's tree model.
 * {@link #fromJson} never throws on bad input: it keeps the current value and returns
 * {@code false}, so a hand-edited config can't brick the client.</p>
 *
 * @param <T> value type; should be immutable, or copied by {@link #sanitize}
 */
public abstract class Setting<T> {

    /** Called after a value change. */
    @FunctionalInterface
    public interface ChangeListener<T> {
        void onChange(T oldValue, T newValue);
    }

    private final String name;
    private final String description;
    private final T defaultValue;
    private T value;
    private BooleanSupplier visibility = () -> true;
    private final List<ChangeListener<T>> listeners = new CopyOnWriteArrayList<>();

    protected Setting(String name, String description, T defaultValue) {
        this.name = Objects.requireNonNull(name, "name");
        this.description = description == null ? "" : description;
        this.defaultValue = Objects.requireNonNull(defaultValue, "defaultValue");
        this.value = defaultValue;
    }

    /** Called once by subclasses after their fields are set, to validate the default. */
    protected final void init() {
        this.value = sanitize(defaultValue);
    }

    public String name() { return name; }
    public String description() { return description; }
    public T defaultValue() { return sanitize(defaultValue); }

    /** @return the current value */
    public T get() { return value; }

    /**
     * Sets the value after {@link #sanitize sanitizing} it.
     *
     * @return whether the stored value changed
     */
    public boolean set(T newValue) {
        T clean = sanitize(Objects.requireNonNull(newValue, "value"));
        T old = this.value;
        if (old.equals(clean)) {
            return false;
        }
        this.value = clean;
        for (ChangeListener<T> l : listeners) {
            l.onChange(old, clean);
        }
        return true;
    }

    /** Restores the default value. */
    public void reset() { set(defaultValue); }

    /** Adds a listener; returns {@code this} for chaining. */
    public Setting<T> onChange(ChangeListener<T> listener) {
        listeners.add(listener);
        return this;
    }

    /** Removes a listener added with {@link #onChange}. */
    public void removeListener(ChangeListener<T> listener) {
        listeners.remove(listener);
    }

    /** Shows this setting in UIs only while {@code predicate} is true. */
    public Setting<T> visibleWhen(BooleanSupplier predicate) {
        this.visibility = Objects.requireNonNull(predicate);
        return this;
    }

    /** @return whether UIs should show this setting right now */
    public boolean isVisible() { return visibility.getAsBoolean(); }

    /** Clamps, snaps or copies a candidate value into something valid. Never returns null. */
    protected abstract T sanitize(T candidate);

    /** @return the current value as JSON */
    public abstract JsonElement toJson();

    /**
     * Parses one value from {@code json} into a candidate value.
     *
     * @return the parsed value, or null if {@code json} isn't valid for this type
     */
    protected abstract T parse(JsonElement json);

    /**
     * Loads the value from JSON.
     *
     * @return {@code true} if the JSON was valid and applied; {@code false} if it was ignored
     */
    public final boolean fromJson(JsonElement json) {
        if (json == null || json.isJsonNull()) {
            return false;
        }
        T parsed;
        try {
            parsed = parse(json);
        } catch (RuntimeException e) {
            return false;
        }
        if (parsed == null) {
            return false;
        }
        set(parsed);
        return true;
    }

    /** @return a short human-readable form of the current value, for chat and the GUI */
    public String displayValue() { return String.valueOf(value); }

    /** @return value suggestions for tab completion in {@code .set} */
    public java.util.List<String> suggestions() {
        return java.util.List.of(displayValue());
    }

    /**
     * Parses a value the user typed (the {@code .set} command).
     *
     * @return whether the text was valid and applied
     */
    public abstract boolean parseAndSet(String text);
}
