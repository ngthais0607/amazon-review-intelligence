package ari.data;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class LongIntCounterTest {

    @Test
    void countsMatchHashMapAcrossResizes() {
        LongIntCounter c = new LongIntCounter(4);   // bắt buộc grow nhiều lần
        Map<Long, Integer> expected = new HashMap<>();
        Random rnd = new Random(42);
        for (int i = 0; i < 200_000; i++) {
            long key = rnd.nextInt(50_000) - 25_000L;   // có cả khóa 0 và khóa âm
            int got = c.increment(key);
            assertEquals((int) expected.merge(key, 1, Integer::sum), got);
        }
        assertEquals(expected.size(), c.size());
        long[] total = {0};
        c.forEachCount(n -> total[0] += n);
        assertEquals(200_000, total[0]);
    }

    @Test
    void zeroKeyIsAValidKey() {
        LongIntCounter c = new LongIntCounter(16);
        assertEquals(1, c.increment(0L));
        assertEquals(2, c.increment(0L));
        assertEquals(1, c.size());
    }

    @Test
    void hashIsStableAndSpreads() {
        assertEquals(LongIntCounter.hash64("AFIXUSER0022"), LongIntCounter.hash64("AFIXUSER0022"));
        assertNotEquals(LongIntCounter.hash64("AFIXUSER0022"), LongIntCounter.hash64("AFIXUSER0023"));
        assertNotEquals(LongIntCounter.hash64(""), LongIntCounter.hash64("\u0000"));
    }
}
