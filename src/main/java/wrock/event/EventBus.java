package wrock.event;

import wrock.util.Profiler;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Typed, priority-ordered event bus.
 *
 * <h2>Design</h2>
 * <ul>
 *   <li><b>Zero allocations on {@link #post}.</b> Each event class maps to an immutable,
 *   pre-sorted {@code Listener[]}. Posting is a map lookup and an array walk. The arrays are
 *   rebuilt (copy-on-write) only on subscribe/unsubscribe.</li>
 *   <li><b>Exact-class dispatch.</b> Listeners get events of exactly their parameter type;
 *   there is no walk up the event hierarchy at post time.</li>
 *   <li><b>Ordering.</b> Higher {@link Subscribe#priority()} first. Ties run in
 *   registration order.</li>
 *   <li><b>Cancellation.</b> Once a {@link CancellableEvent} is cancelled, later listeners
 *   are skipped unless they set {@link Subscribe#receiveCancelled()}.</li>
 *   <li><b>Isolation.</b> A listener that throws is reported through the error handler and
 *   the remaining listeners still run, so one broken module can't take down a tick.</li>
 *   <li><b>Threading.</b> Registration is synchronized and may happen from any thread;
 *   posting is lock-free. A post that's already running keeps the array it started with.</li>
 * </ul>
 */
public final class EventBus {

    /** Functional listener for {@link #subscribe(Class, int, Handler)}. */
    @FunctionalInterface
    public interface Handler<T extends Event> {
        void handle(T event);
    }

    /** Receives listener exceptions. */
    @FunctionalInterface
    public interface ErrorHandler {
        void onError(String listenerName, Event event, Throwable error);
    }

    /** Handle returned by {@link #subscribe}; call {@link #unsubscribe()} to remove the listener. */
    public interface Subscription {
        void unsubscribe();
    }

    private static final MethodType HANDLER_TYPE = MethodType.methodType(void.class, Event.class);
    private static final Listener[] EMPTY = new Listener[0];
    private static final Comparator<Listener> ORDER =
            Comparator.comparingInt((Listener l) -> -l.priority).thenComparingLong(l -> l.sequence);

    /** Read lock-free by {@link #post}; replaced wholesale under {@link #lock}. */
    private final Map<Class<?>, Listener[]> listeners = new ConcurrentHashMap<>();
    private final Map<Object, List<Listener>> byOwner = new IdentityHashMap<>();
    private final Map<Class<?>, List<MethodInfo>> scanCache = new HashMap<>();
    private final Object lock = new Object();
    private volatile Profiler profiler;
    private volatile java.util.function.Function<Object, String> sectionNamer;
    private final ErrorHandler errorHandler;
    private long sequence;

    /** Creates a bus that reports listener exceptions to {@code errorHandler}. */
    public EventBus(ErrorHandler errorHandler) {
        this.errorHandler = errorHandler;
    }

    /**
     * Registers every {@link Subscribe} method on {@code owner} (including inherited ones).
     * Registering the same object twice has no effect.
     *
     * @throws IllegalArgumentException if a {@code @Subscribe} method has the wrong shape
     */
    /**
     * Times listeners in {@code profiler}. {@code namer} maps a registered owner to its section
     * prefix (null = don't profile that owner); each listener becomes "prefix · EventName".
     * Applies to owners registered after this call. Profiler calls off the profiler's thread
     * are ignored by the profiler itself.
     */
    public void setProfiler(Profiler profiler, java.util.function.Function<Object, String> namer) {
        this.profiler = profiler;
        this.sectionNamer = namer;
    }

    public void register(Object owner) {
        synchronized (lock) {
            if (byOwner.containsKey(owner)) {
                return;
            }
            List<MethodInfo> methods = scan(owner.getClass());
            List<Listener> created = new ArrayList<>(methods.size());
            for (MethodInfo info : methods) {
                MethodHandle bound = Modifier.isStatic(info.method.getModifiers())
                        ? info.handle
                        : info.handle.bindTo(owner);
                Listener l = new Listener(info.eventType, info.priority, info.receiveCancelled,
                        sequence++, bound.asType(HANDLER_TYPE), null,
                        owner.getClass().getSimpleName() + "#" + info.method.getName());
                String ownerSection = sectionNamer == null ? null : sectionNamer.apply(owner);
                if (ownerSection != null) {
                    String event = info.eventType.getName();
                    l.section = ownerSection + " · " + event.substring(event.lastIndexOf('.') + 1).replace('$', '.');
                }
                created.add(l);
            }
            byOwner.put(owner, created);
            for (Listener l : created) {
                add(l);
            }
        }
    }

    /** Removes every listener that {@link #register} added for {@code owner}. */
    public void unregister(Object owner) {
        synchronized (lock) {
            List<Listener> removed = byOwner.remove(owner);
            if (removed != null) {
                for (Listener l : removed) {
                    remove(l);
                }
            }
        }
    }

    /** @return whether {@code owner} is currently registered */
    public boolean isRegistered(Object owner) {
        synchronized (lock) {
            return byOwner.containsKey(owner);
        }
    }

    /** Subscribes a lambda. The returned handle removes it again. */
    @SuppressWarnings("unchecked")
    public <T extends Event> Subscription subscribe(Class<T> type, int priority, Handler<? super T> handler) {
        synchronized (lock) {
            Listener l = new Listener(type, priority, false, sequence++, null,
                    (Handler<Event>) (Handler<?>) handler, type.getSimpleName() + " lambda");
            add(l);
            return () -> {
                synchronized (lock) {
                    remove(l);
                }
            };
        }
    }

    /**
     * Delivers {@code event} to its listeners and returns it, so callers can read mutations or
     * cancellation: {@code if (bus.post(e).isCancelled()) ...}. Doesn't allocate.
     */
    public <T extends Event> T post(T event) {
        Listener[] arr = listeners.get(event.getClass());
        if (arr == null) {
            return event;
        }
        CancellableEvent cancellable = event instanceof CancellableEvent c ? c : null;
        for (Listener l : arr) {
            if (cancellable != null && cancellable.isCancelled() && !l.receiveCancelled) {
                continue;
            }
            Profiler prof = l.section == null ? null : profiler;
            if (prof != null) {
                prof.push(l.section);
            }
            try {
                if (l.handle != null) {
                    l.handle.invokeExact((Event) event);
                } else {
                    l.lambda.handle(event);
                }
            } catch (Throwable t) {
                errorHandler.onError(l.name, event, t);
            } finally {
                if (prof != null) {
                    prof.pop();
                }
            }
        }
        return event;
    }

    /** @return whether anything listens for exactly {@code type}; lets callers skip building an event */
    public boolean hasListeners(Class<? extends Event> type) {
        Listener[] arr = listeners.get(type);
        return arr != null && arr.length > 0;
    }

    /** @return the number of listeners for exactly {@code type} */
    public int listenerCount(Class<? extends Event> type) {
        Listener[] arr = listeners.get(type);
        return arr == null ? 0 : arr.length;
    }

    // ---- internals (call with lock held) ----

    private void add(Listener l) {
        Listener[] old = listeners.getOrDefault(l.eventType, EMPTY);
        Listener[] next = Arrays.copyOf(old, old.length + 1);
        next[old.length] = l;
        Arrays.sort(next, ORDER);
        listeners.put(l.eventType, next);
    }

    private void remove(Listener l) {
        Listener[] old = listeners.get(l.eventType);
        if (old == null) {
            return;
        }
        int idx = -1;
        for (int i = 0; i < old.length; i++) {
            if (old[i] == l) {
                idx = i;
                break;
            }
        }
        if (idx < 0) {
            return;
        }
        if (old.length == 1) {
            listeners.remove(l.eventType);
            return;
        }
        Listener[] next = new Listener[old.length - 1];
        System.arraycopy(old, 0, next, 0, idx);
        System.arraycopy(old, idx + 1, next, idx, old.length - idx - 1);
        listeners.put(l.eventType, next);
    }

    private List<MethodInfo> scan(Class<?> type) {
        List<MethodInfo> cached = scanCache.get(type);
        if (cached != null) {
            return cached;
        }
        List<MethodInfo> found = new ArrayList<>();
        Set<String> seenSignatures = new HashSet<>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.isSynthetic() || m.isBridge()) {
                    continue;
                }
                String sig = m.getName() + Arrays.toString(m.getParameterTypes());
                boolean overridden = !seenSignatures.add(sig) && !Modifier.isPrivate(m.getModifiers());
                Subscribe sub = m.getAnnotation(Subscribe.class);
                if (sub == null || overridden) {
                    continue;
                }
                Class<?>[] params = m.getParameterTypes();
                if (params.length != 1 || !Event.class.isAssignableFrom(params[0]) || m.getReturnType() != void.class) {
                    throw new IllegalArgumentException("@Subscribe method " + c.getName() + "#" + m.getName()
                            + " must return void and take exactly one Event parameter");
                }
                try {
                    m.setAccessible(true);
                    MethodHandle h = MethodHandles.lookup().unreflect(m);
                    found.add(new MethodInfo(m, params[0], sub.priority(), sub.receiveCancelled(), h));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException("Cannot access listener " + m, e);
                }
            }
        }
        List<MethodInfo> result = Collections.unmodifiableList(found);
        scanCache.put(type, result);
        return result;
    }

    private record MethodInfo(Method method, Class<?> eventType, int priority, boolean receiveCancelled,
                              MethodHandle handle) {
    }

    private static final class Listener {
        final Class<?> eventType;
        final int priority;
        final boolean receiveCancelled;
        final long sequence;
        final MethodHandle handle;
        final Handler<Event> lambda;
        final String name;
        /** Profiler section for this listener, or null when it isn't profiled. */
        String section;

        Listener(Class<?> eventType, int priority, boolean receiveCancelled, long sequence,
                 MethodHandle handle, Handler<Event> lambda, String name) {
            this.eventType = eventType;
            this.priority = priority;
            this.receiveCancelled = receiveCancelled;
            this.sequence = sequence;
            this.handle = handle;
            this.lambda = lambda;
            this.name = name;
        }
    }
}
