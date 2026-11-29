package wrock.event;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a method as an event listener. The method may be static or an instance method, must take
 * exactly one parameter whose type extends {@link Event}, and return {@code void}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Subscribe {
    /** Higher runs first. Listeners with equal priority run in registration order. */
    int priority() default Priority.NORMAL;

    /** If true, the listener still runs after an earlier listener cancelled the event. */
    boolean receiveCancelled() default false;
}
