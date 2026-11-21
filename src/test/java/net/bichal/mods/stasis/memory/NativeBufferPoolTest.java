package net.bichal.mods.stasis.memory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * NativeBufferPool allocates real off-heap memory via LWJGL's MemoryUtil (not
 * a GL call -- no display/GPU context needed, just LWJGL's core native
 * library), so unlike QuadMesh/GpuBuffer/StasisShader this is actually
 * testable headless. INSTANCE is a process-wide singleton, so every test
 * cleans up after itself via freeAll() rather than assuming a pristine pool.
 */
class NativeBufferPoolTest {

    @AfterEach
    void cleanUp() {
        NativeBufferPool.INSTANCE.freeAll();
    }

    @Test
    void acquiredBufferHasAtLeastTheRequestedCapacity() {
        ByteBuffer buffer = NativeBufferPool.INSTANCE.acquire(100);
        try {
            assertTrue(buffer.capacity() >= 100);
        } finally {
            NativeBufferPool.INSTANCE.release(buffer);
        }
    }

    @Test
    void acquiredBufferIsClearedReadyToWrite() {
        ByteBuffer buffer = NativeBufferPool.INSTANCE.acquire(64);
        try {
            assertEquals(0, buffer.position());
            assertEquals(buffer.capacity(), buffer.limit());
        } finally {
            NativeBufferPool.INSTANCE.release(buffer);
        }
    }

    @Test
    void releasedBufferIsReusedRatherThanReallocated() {
        ByteBuffer first = NativeBufferPool.INSTANCE.acquire(128);
        NativeBufferPool.INSTANCE.release(first);
        ByteBuffer second = NativeBufferPool.INSTANCE.acquire(128);
        try {
            assertSame(first, second, "the same bucket size should hand back the pooled instance, not allocate a new one");
        } finally {
            NativeBufferPool.INSTANCE.release(second);
        }
    }

    @Test
    void freeAllResetsPooledBytesToZero() {
        ByteBuffer buffer = NativeBufferPool.INSTANCE.acquire(256);
        NativeBufferPool.INSTANCE.release(buffer);
        assertTrue(NativeBufferPool.INSTANCE.pooledBytes() > 0);

        NativeBufferPool.INSTANCE.freeAll();

        assertEquals(0, NativeBufferPool.INSTANCE.pooledBytes());
    }
}
