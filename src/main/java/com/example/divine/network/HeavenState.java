package com.example.divine.network;

/** The client's copy of when the heavenly sky ends. Holds no client-only classes. */
public final class HeavenState {
    public static volatile long endGameTime = -1L;

    private HeavenState() {
    }
}
