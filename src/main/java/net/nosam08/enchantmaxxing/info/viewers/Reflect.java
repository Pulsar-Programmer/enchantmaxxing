package net.nosam08.enchantmaxxing.info.viewers;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Tiny reflection helpers for the recipe viewer hooks. FTT talks to EMI, JEI and REI only through
 * these, so it needs none of them to build or run: a viewer that isn't installed is simply never asked.
 * Nothing here touches Minecraft classes, which keeps the hooks testable on their own.
 */
public final class Reflect {

    private Reflect() {}

    /** Thrown when a call can't be made: the class or method is missing, or the call itself threw. */
    public static final class BridgeException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public BridgeException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** Loads a class by name with the loader that loaded FTT (Fabric's, in game). */
    public static Class<?> type(String className) {
        try {
            return Class.forName(className, true, Reflect.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            throw new BridgeException("Class not found: " + className, e);
        }
    }

    /** Calls a public static method, such as {@code EmiApi.getHoveredStack(false)}. */
    public static Object callStatic(String className, String name, Object... args) {
        Class<?> owner = type(className);
        Method method = find(owner, name, args, true);
        if (method == null) {
            throw new BridgeException("No static method " + className + "." + name + " taking " + args.length + " argument(s)", null);
        }
        return invoke(method, null, args);
    }

    /** Reads a public static field, such as {@code VanillaTypes.ITEM_STACK}. */
    public static Object staticField(String className, String name) {
        try {
            return type(className).getField(name).get(null);
        } catch (ReflectiveOperationException e) {
            throw new BridgeException("No static field " + className + "." + name, e);
        }
    }

    /** Calls a public instance method on {@code target}. Returns null when {@code target} is null. */
    public static Object call(Object target, String name, Object... args) {
        if (target == null) {
            return null;
        }
        Method method = find(target.getClass(), name, args, false);
        if (method == null) {
            throw new BridgeException("No method " + target.getClass().getName() + "." + name + " taking " + args.length + " argument(s)", null);
        }
        return invoke(method, target, args);
    }

    /** Whether {@code target} has a public method with this name that takes these arguments. */
    public static boolean has(Object target, String name, Object... args) {
        return target != null && find(target.getClass(), name, args, false) != null;
    }

    /** Unwraps an {@link Optional} (JEI returns some lookups wrapped); anything else is returned as is. */
    public static Object unwrap(Object value) {
        if (value instanceof Optional<?> optional) {
            return optional.orElse(null);
        }
        return value;
    }

    private static Object invoke(Method method, Object target, Object[] args) {
        try {
            return method.invoke(target, args);
        } catch (IllegalAccessException e) {
            try {
                method.setAccessible(true);
                return method.invoke(target, args);
            } catch (ReflectiveOperationException | RuntimeException again) {
                throw new BridgeException("Can't call " + method, again);
            }
        } catch (InvocationTargetException e) {
            throw new BridgeException("Call to " + method + " threw", e.getCause());
        }
    }

    /**
     * Finds a method by name and arguments. Methods declared by a public type (usually the API
     * interface) win over the same method on a hidden implementation class, so the call is allowed.
     */
    static Method find(Class<?> start, String name, Object[] args, boolean wantStatic) {
        Method fallback = null;
        ArrayDeque<Class<?>> queue = new ArrayDeque<>();
        Set<Class<?>> seen = new HashSet<>();
        queue.add(start);
        while (!queue.isEmpty()) {
            Class<?> type = queue.poll();
            if (!seen.add(type)) {
                continue;
            }
            for (Method method : type.getDeclaredMethods()) {
                if (!method.getName().equals(name)
                        || Modifier.isStatic(method.getModifiers()) != wantStatic
                        || !Modifier.isPublic(method.getModifiers())
                        || !accepts(method.getParameterTypes(), args)) {
                    continue;
                }
                if (Modifier.isPublic(type.getModifiers())) {
                    return method;
                }
                if (fallback == null) {
                    fallback = method;
                }
            }
            if (wantStatic) {
                continue; // Static methods aren't inherited from interfaces, and we ask the owner directly.
            }
            if (type.getSuperclass() != null) {
                queue.add(type.getSuperclass());
            }
            for (Class<?> parent : type.getInterfaces()) {
                queue.add(parent);
            }
        }
        return fallback;
    }

    private static boolean accepts(Class<?>[] params, Object[] args) {
        if (params.length != args.length) {
            return false;
        }
        for (int i = 0; i < params.length; i++) {
            Object arg = args[i];
            Class<?> param = box(params[i]);
            if (arg == null) {
                if (params[i].isPrimitive()) {
                    return false;
                }
            } else if (!param.isInstance(arg)) {
                return false;
            }
        }
        return true;
    }

    private static Class<?> box(Class<?> type) {
        if (!type.isPrimitive()) return type;
        if (type == boolean.class) return Boolean.class;
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == double.class) return Double.class;
        if (type == float.class) return Float.class;
        if (type == short.class) return Short.class;
        if (type == byte.class) return Byte.class;
        if (type == char.class) return Character.class;
        return Void.class;
    }
}
