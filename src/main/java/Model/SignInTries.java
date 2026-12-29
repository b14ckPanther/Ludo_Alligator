package Model;

/**
 * The wrong sign-in tries so far (A-AUT-3). They are kept in the account file, so closing the game doesn't give new tries.
 *
 * @param wrong       wrong tries in a row since the last lock
 * @param lockedUntil the moment sign-in opens again, in milliseconds of the clock, or 0
 */
record SignInTries(int wrong, long lockedUntil) {
    static final SignInTries NONE = new SignInTries(0, 0);

    SignInTries {
        if (wrong < 0 || wrong >= AdminAuth.MAX_ATTEMPTS || lockedUntil < 0) {
            throw new IllegalArgumentException("A value is not possible");
        }
    }

    /** One more wrong try at this moment. The fifth one locks. */
    SignInTries oneMore(long now) {
        return wrong + 1 < AdminAuth.MAX_ATTEMPTS ? new SignInTries(wrong + 1, 0)
                : new SignInTries(0, now + AdminAuth.LOCK_MILLIS);
    }

    int left() {
        return AdminAuth.MAX_ATTEMPTS - wrong;
    }

    boolean isLocked(long now) {
        return now < lockedUntil;
    }

    /** A clock that was set back must not make the lock longer than it is. */
    SignInTries notLongerThanALock(long now) {
        return lockedUntil > now + AdminAuth.LOCK_MILLIS ? new SignInTries(wrong, now + AdminAuth.LOCK_MILLIS) : this;
    }
}
