package net.bichal.mods.stasis.memory;

import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Off-heap {@link ByteBuffer} pool keyed by power-of-two capacity.
 *
 * <p>Every byte buffer Stasis writes geometry into comes from here. Buffers are
 * allocated with {@link MemoryUtil#memAlloc(int)} (outside the JVM heap, so they
 * never move and never trigger a GC pause) and returned to a free-list instead of
 * being freed, so steady-state operation does zero native allocation once the
 * pool has warmed up. Call {@link #release(ByteBuffer)} exactly once per buffer
 * obtained from {@link #acquire(int)}; buffers are cleared (position/limit reset)
 * on release, never zeroed, so callers must not assume prior contents are gone.
 *
 * <p>Render-thread only. Not synchronized beyond the lock-free free-lists because
 * Stasis never touches geometry buffers off the render thread.
 */
public final class NativeBufferPool {

    public static final NativeBufferPool INSTANCE = new NativeBufferPool();

    private final ConcurrentHashMap<Integer, ArrayDeque<ByteBuffer>> freeLists = new ConcurrentHashMap<>();
    private volatile long pooledBytes;

    private NativeBufferPool() {
    }

    /** Smallest power-of-two capacity, in bytes, that fits {@code minBytes}. */
    private static int poolBucket(int minBytes) {
        int bucket = Integer.highestOneBit(Math.max(minBytes, 1));
        if (bucket < minBytes) {
            bucket <<= 1;
        }
        return Math.max(bucket, 256);
    }

    /** Returns a direct buffer with capacity >= {@code minBytes}; position 0, limit == capacity. */
    public ByteBuffer acquire(int minBytes) {
        int bucket = poolBucket(minBytes);
        ArrayDeque<ByteBuffer> freeList = freeLists.computeIfAbsent(bucket, b -> new ArrayDeque<>());
        ByteBuffer buffer;
        synchronized (freeList) {
            buffer = freeList.poll();
        }
        if (buffer == null) {
            buffer = MemoryUtil.memAlloc(bucket);
            pooledBytes += bucket;
        }
        buffer.clear();
        return buffer;
    }

    /** Returns a buffer previously obtained from {@link #acquire(int)} to the pool. */
    public void release(ByteBuffer buffer) {
        if (buffer == null) {
            return;
        }
        int bucket = buffer.capacity();
        buffer.clear();
        ArrayDeque<ByteBuffer> freeList = freeLists.computeIfAbsent(bucket, b -> new ArrayDeque<>());
        synchronized (freeList) {
            freeList.add(buffer);
        }
    }

    /** Frees every pooled buffer. Call on GL context loss / mod shutdown only. */
    public void freeAll() {
        freeLists.forEach((bucket, freeList) -> {
            synchronized (freeList) {
                ByteBuffer buffer;
                while ((buffer = freeList.poll()) != null) {
                    MemoryUtil.memFree(buffer);
                }
            }
        });
        pooledBytes = 0;
    }

    public long pooledBytes() {
        return pooledBytes;
    }
}
