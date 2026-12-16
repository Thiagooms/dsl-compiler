package com.uepb.pcode;

/**
 * Hands out P-code memory addresses ($0, $1, ...). A block saves a marker when it
 * starts and restores it when it ends, so the addresses of its variables are reused.
 */
public class AddressAllocator {

    private int next;

    public AddressAllocator(int firstFree) {
        this.next = firstFree;
    }

    public int allocate() {
        return next++;
    }

    public int marker() {
        return next;
    }

    public void restore(int marker) {
        next = marker;
    }
}
