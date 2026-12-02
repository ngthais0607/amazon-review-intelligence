package ari.data;

import java.util.function.IntConsumer;

/**
 * Bảng đếm {@code long → int} dùng mảng nguyên thủy, open addressing, dò tuyến tính.
 *
 * Dùng để đếm review mỗi user và phát hiện bản ghi trùng trên file hàng triệu dòng:
 * mỗi khóa chỉ tốn 12 byte (khoảng 16–24 byte tính cả ô trống), so với khoảng 130 byte
 * của {@code HashMap<String, Integer>}. Khóa là hash 64-bit của chuỗi gốc
 * ({@link #hash64(String)}).
 */
final class LongIntCounter {

    private static final long EMPTY = 0L;
    /** Thay cho khóa 0 vì 0 đánh dấu ô trống. */
    private static final long ZERO_KEY = 0x9E3779B97F4A7C15L;
    private static final double MAX_LOAD = 0.75;

    private long[] keys;
    private int[] counts;
    private int size;
    private int mask;

    LongIntCounter(int expected) {
        int cap = Integer.highestOneBit(Math.max(16, (int) Math.min(1 << 30, expected / MAX_LOAD + 1)) - 1) << 1;
        keys = new long[cap];
        counts = new int[cap];
        mask = cap - 1;
    }

    /** Tăng đếm của {@code key} thêm 1, trả về giá trị mới. */
    int increment(long key) {
        if (key == EMPTY) {
            key = ZERO_KEY;
        }
        int i = slot(key);
        while (keys[i] != EMPTY) {
            if (keys[i] == key) {
                return ++counts[i];
            }
            i = (i + 1) & mask;
        }
        keys[i] = key;
        counts[i] = 1;
        if (++size > keys.length * MAX_LOAD) {
            grow();
        }
        return 1;
    }

    int size() {
        return size;
    }

    /** Giá trị đếm của {@code key}, 0 nếu chưa có. */
    int get(long key) {
        if (key == EMPTY) {
            key = ZERO_KEY;
        }
        int i = slot(key);
        while (keys[i] != EMPTY) {
            if (keys[i] == key) {
                return counts[i];
            }
            i = (i + 1) & mask;
        }
        return 0;
    }

    /** Các khóa có đếm ≥ {@code min}, đã sắp tăng dần (thứ tự tất định). */
    long[] keysWithCountAtLeast(int min) {
        int n = 0;
        for (int i = 0; i < keys.length; i++) {
            if (keys[i] != EMPTY && counts[i] >= min) {
                n++;
            }
        }
        long[] out = new long[n];
        int j = 0;
        for (int i = 0; i < keys.length; i++) {
            if (keys[i] != EMPTY && counts[i] >= min) {
                out[j++] = keys[i];
            }
        }
        java.util.Arrays.sort(out);
        return out;
    }

    /** Gọi {@code action} với giá trị đếm của từng khóa (thứ tự không xác định). */
    void forEachCount(IntConsumer action) {
        for (int i = 0; i < keys.length; i++) {
            if (keys[i] != EMPTY) {
                action.accept(counts[i]);
            }
        }
    }

    private int slot(long key) {
        return (int) fmix64(key) & mask;
    }

    private void grow() {
        long[] oldKeys = keys;
        int[] oldCounts = counts;
        if (oldKeys.length >= 1 << 30) {
            throw new IllegalStateException("LongIntCounter too large");
        }
        keys = new long[oldKeys.length << 1];
        counts = new int[oldKeys.length << 1];
        mask = keys.length - 1;
        for (int j = 0; j < oldKeys.length; j++) {
            if (oldKeys[j] != EMPTY) {
                int i = slot(oldKeys[j]);
                while (keys[i] != EMPTY) {
                    i = (i + 1) & mask;
                }
                keys[i] = oldKeys[j];
                counts[i] = oldCounts[j];
            }
        }
    }

    /** FNV-1a 64-bit trên các ký tự, trộn thêm bằng fmix64 của MurmurHash3. */
    static long hash64(String s) {
        long h = 0xcbf29ce484222325L;
        for (int i = 0; i < s.length(); i++) {
            h ^= s.charAt(i);
            h *= 0x100000001b3L;
        }
        return fmix64(h ^ s.length());
    }

    static long fmix64(long k) {
        k ^= k >>> 33;
        k *= 0xff51afd7ed558ccdL;
        k ^= k >>> 33;
        k *= 0xc4ceb9fe1a85ec53L;
        k ^= k >>> 33;
        return k;
    }
}
