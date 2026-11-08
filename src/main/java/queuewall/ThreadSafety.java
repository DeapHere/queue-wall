package queuewall;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.Feature;

/**
 * Shared state that 1.0 world generation assumes it has to itself, and what Queue Wall's generator threads use
 * instead. The main thread always uses vanilla's own state.
 */
public final class ThreadSafety {
    /**
     * Chunk population (trees, ores, flowers, lakes...) keeps its working state in objects every world shares: each
     * biome's decorator, the biomes' tree features, and FallingBlock.fallImmediately. Generator threads get their own
     * copies of those (decorator, tree and the fall flag below), so they populate in parallel. Only if making the copies
     * doesn't work in this game version do they fall back to populating one chunk at a time with this lock.
     */
    public static final ReentrantLock POPULATE = new ReentrantLock();

    private static volatile Boolean parallelPopulate;
    private static Set<Object> sharedFeatures;
    private static final ThreadLocal<Map<Object, Object>> COPIES = ThreadLocal.withInitial(IdentityHashMap::new);
    private static final ThreadLocal<boolean[]> FALL_IMMEDIATELY = ThreadLocal.withInitial(() -> new boolean[1]);
    private static Method allocateInstance;
    private static Object unsafe;

    /**
     * Whether generator threads can populate in parallel: true once copying every biome's decorator and tree features
     * has worked. Checked once.
     */
    public static boolean parallelPopulate() {
        Boolean p = parallelPopulate;
        if (p == null) {
            synchronized (ThreadSafety.class) {
                if (parallelPopulate == null) {
                    boolean ok;
                    try {
                        Class<?> u = Class.forName("sun.misc.Unsafe");
                        Field f = u.getDeclaredField("theUnsafe");
                        f.setAccessible(true);
                        unsafe = f.get(null);
                        allocateInstance = u.getMethod("allocateInstance", Class.class);
                        Set<Object> shared = Collections.newSetFromMap(new IdentityHashMap<>());
                        for (Biome b : Biome.BY_ID) {
                            if (b == null) continue;
                            for (Class<?> c = b.getClass(); c != Object.class; c = c.getSuperclass()) {
                                for (Field bf : c.getDeclaredFields()) {
                                    if (Modifier.isStatic(bf.getModifiers()) || !Feature.class.isAssignableFrom(bf.getType())) continue;
                                    bf.setAccessible(true);
                                    Object v = bf.get(b);
                                    if (v != null) shared.add(v);
                                }
                            }
                            // a trial copy of everything a generator thread will copy, on this (any) thread
                            deepCopy(b.decorator);
                        }
                        for (Object o : shared) deepCopy(o);
                        sharedFeatures = shared;
                        ok = true;
                    } catch (Throwable t) {
                        QueueWall.log("can't copy the biome decorators (" + t + "), populating one chunk at a time");
                        ok = false;
                    }
                    parallelPopulate = ok;
                }
                p = parallelPopulate;
            }
        }
        return p;
    }

    /** The decorator a biome decorates with: on a generator thread, this thread's own copy of it. */
    public static <T> T decorator(T decorator) {
        return GenThread.isCurrent() && parallelPopulate() ? copyFor(decorator) : decorator;
    }

    /** A tree a biome picked: if it's one of the biomes' shared tree objects, on a generator thread this thread's copy. */
    public static <T> T feature(T feature) {
        if (feature == null || !GenThread.isCurrent() || !parallelPopulate() || !sharedFeatures.contains(feature)) return feature;
        return copyFor(feature);
    }

    /** FallingBlock.fallImmediately for generator threads, which each have their own. */
    public static boolean[] fallImmediately() {
        return GenThread.isCurrent() && parallelPopulate() ? FALL_IMMEDIATELY.get() : null;
    }

    /** A flowing liquid block's working state (FlowingLiquidBlock keeps it in the block, which every world shares). */
    public static final class LiquidState {
        public int adjacentSources;
        public final boolean[] spread = new boolean[4];
        public final int[] distanceToGap = new int[4];
    }

    private static final ThreadLocal<Map<Object, LiquidState>> LIQUIDS = ThreadLocal.withInitial(IdentityHashMap::new);

    /** On a generator thread, that thread's own working state for this liquid block, otherwise null (the block's own). */
    public static LiquidState liquid(Object block) {
        if (!GenThread.isCurrent() || !parallelPopulate()) return null;
        return LIQUIDS.get().computeIfAbsent(block, b -> new LiquidState());
    }

    @SuppressWarnings("unchecked")
    private static <T> T copyFor(T original) {
        Map<Object, Object> copies = COPIES.get();
        Object c = copies.get(original);
        if (c == null) {
            try {
                c = deepCopy(original);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException("couldn't copy " + original.getClass(), e);
            }
            copies.put(original, c);
        }
        return (T) c;
    }

    /**
     * A copy of a decorator or feature with the same settings and none of its working state shared: features inside
     * it are copied too, arrays are copied, a Random is a new one (vanilla reseeds it before use) and the world it's
     * working in starts empty, as in an object that isn't decorating right now.
     */
    private static Object deepCopy(Object o) throws ReflectiveOperationException {
        Class<?> cls = o.getClass();
        Object copy = allocateInstance.invoke(unsafe, cls);
        for (Class<?> c = cls; c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                Object v = f.get(o);
                if (v instanceof Feature) v = deepCopy(v);
                else if (v instanceof Random) v = new Random();
                else if (v instanceof World) v = null;
                else if (v != null && v.getClass().isArray()) v = copyArray(v);
                f.set(copy, v);
            }
        }
        return copy;
    }

    private static Object copyArray(Object a) {
        int n = Array.getLength(a);
        Object c = Array.newInstance(a.getClass().getComponentType(), n);
        for (int i = 0; i < n; i++) {
            Object v = Array.get(a, i);
            Array.set(c, i, v != null && v.getClass().isArray() ? copyArray(v) : v);
        }
        return c;
    }

    /** A generator thread's own copy of IntCache's static fields, starting out as vanilla's initial values. */
    public static final class IntCacheState {
        public int maxSize = 256;
        public final List<int[]> tcache = new ArrayList<>();
        public final List<int[]> tallocated = new ArrayList<>();
        public final List<int[]> cache = new ArrayList<>();
        public final List<int[]> allocated = new ArrayList<>();
    }

    private static final ThreadLocal<IntCacheState> INT_CACHE = ThreadLocal.withInitial(IntCacheState::new);

    /**
     * Gives this generator thread a fresh IntCache state, the state a new game starts with. Called before every world,
     * so nothing carries over from the worlds this thread made before, above all ones reset while still generating
     * (without this, after enough of those the pool could hand out arrays still in use and worlds failed to generate).
     */
    public static void freshIntCache() {
        INT_CACHE.set(new IntCacheState());
    }

    /** This thread's IntCache state, or null for every thread that isn't a generator thread. */
    public static IntCacheState intCache() {
        return GenThread.isCurrent() ? INT_CACHE.get() : null;
    }

    private ThreadSafety() {}
}
