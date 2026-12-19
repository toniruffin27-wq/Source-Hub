package com.source.hub;

/**
 * Process-lifetime PIN unlock state (0110).
 * Unlocks once at cold start and persists across backgrounding, Home, screen-off, sleep, and DeX.
 * Only locks again on manual Lock or process death.
 */
public final class PinSession {
    public static final String EXPECTED_PIN = "0110";
    private static volatile boolean unlocked = false;

    private PinSession() {}

    public static boolean isUnlocked() {
        return unlocked;
    }

    public static boolean verifyAndUnlock(String pin) {
        if (EXPECTED_PIN.equals(pin)) {
            unlocked = true;
            return true;
        }
        return false;
    }

    public static void lockManually() {
        unlocked = false;
    }

    public static void resetForTests() {
        unlocked = false;
    }
}
