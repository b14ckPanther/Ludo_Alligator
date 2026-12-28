package Model;

import java.lang.StackWalker.StackFrame;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Tells the X-ray which code of the game runs, while it runs. A method that should be seen has one line,
 * {@link #here()}. Who called it is not written down anywhere: it is read from the real call stack.
 *
 * <p>Without the X-ray nobody watches and the line does nothing. Only the thread that turned the X-ray on is
 * watched, so games that are played on other threads are never mixed in.
 */
public final class Trace {
    /** The three parts of the program. */
    public enum Part { CONTROLLER, MODEL, VIEW }

    /** A method of a class. */
    public record Call(Part part, String type, String method) { }

    /**
     * One method that ran.
     *
     * @param callers  the methods of other classes that led to it, the one that called it first; empty if it was the player
     * @param event    the game told a listener (Observer), instead of a direct call
     * @param strategy the class is one of several that can take this place (Strategy)
     */
    public record Step(Call call, List<Call> callers, boolean event, boolean strategy) { }

    /** Sees what runs. */
    public interface Watcher {
        /** The player or the computer does the next thing. */
        void begins();

        void ran(Step step);
    }

    private static final Set<String> EVENTS = Arrays.stream(GameListener.class.getMethods())
            .map(java.lang.reflect.Method::getName).collect(Collectors.toUnmodifiableSet());
    /** Classes that only pass a call on: they would hide who really called. */
    private static final Set<String> PASSING_ON = Set.of("Sequencer");
    private static final StackWalker STACK = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    private static volatile Watcher watcher;
    private static volatile Thread watched;

    private Trace() {
    }

    /** From now on this watcher sees what runs on the thread of the caller; null ends it. */
    public static void watch(Watcher next) {
        watched = Thread.currentThread();
        watcher = next;
    }

    /** The watcher of now, or null. */
    public static Watcher watcher() {
        return watcher;
    }

    /** The first method of something a player does. */
    public static void begin() {
        Watcher now = watcher;
        if (now != null && Thread.currentThread() == watched) {
            now.begins();
            now.ran(new Step(step().call(), List.of(), false, false));
        }
    }

    /** The method that calls this runs now. */
    public static void here() {
        Watcher now = watcher;
        if (now != null && Thread.currentThread() == watched) {
            now.ran(step());
        }
    }

    private static Step step() {
        List<StackFrame> frames = STACK.walk(all -> all.filter(f -> f.getDeclaringClass() != Trace.class
                && part(f.getDeclaringClass()).isPresent()).limit(40).toList());
        Class<?> type = outer(frames.get(0).getDeclaringClass());
        Call call = call(frames.get(0));
        List<Call> callers = new ArrayList<>();
        Class<?> before = type;
        for (StackFrame frame : frames) {
            Class<?> now = outer(frame.getDeclaringClass());
            if (PASSING_ON.contains(now.getSimpleName())) {
                break; // it was put into a queue before: the frames under it have nothing to do with it
            }
            if (now == before && !callers.isEmpty()) {
                callers.set(callers.size() - 1, call(frame)); // the method that was called from outside
            } else if (now != before) {
                callers.add(call(frame));
            }
            before = now;
        }
        boolean event = GameListener.class.isAssignableFrom(type) && EVENTS.contains(call.method())
                && !callers.isEmpty() && callers.get(0).part() == Part.MODEL;
        boolean strategy = MoveStrategy.class.isAssignableFrom(type) || DiceStrategy.class.isAssignableFrom(type);
        return new Step(call, List.copyOf(callers), event, strategy);
    }

    private static Call call(StackFrame frame) {
        Class<?> type = outer(frame.getDeclaringClass());
        return new Call(part(type).orElseThrow(), type.getSimpleName(), method(frame.getMethodName()));
    }

    /** The name in the code: the compiler calls a lambda in {@code rolled} something like {@code lambda$rolled$3}. */
    static String method(String name) {
        if (name.startsWith("lambda$")) {
            return name.substring(7, name.lastIndexOf('$'));
        }
        return name;
    }

    private static Class<?> outer(Class<?> type) {
        Class<?> now = type;
        while (now.getEnclosingClass() != null) {
            now = now.getEnclosingClass();
        }
        return now;
    }

    private static Optional<Part> part(Class<?> type) {
        String name = type.getPackageName();
        return name.equals("Controller") ? Optional.of(Part.CONTROLLER)
                : name.equals("Model") ? Optional.of(Part.MODEL)
                : name.equals("View") || name.startsWith("View.") && !name.equals("View.ui") ? Optional.of(Part.VIEW)
                : Optional.empty();
    }
}
