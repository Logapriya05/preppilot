package com.preppilot.shared.api;

import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;

/** For requests that carry a request ID, which a phone may send twice at the same moment. */
public final class Repeats {
    private Repeats() {}

    /**
     * Runs a transaction again if the database refused it. When the first copy of the same request won the race, the
     * second run finds its result. Any other conflict fails again. Call it outside a transaction.
     */
    public static <T> T onceMore(Supplier<T> transaction) {
        try {
            return transaction.get();
        } catch (DataIntegrityViolationException ex) {
            return transaction.get();
        }
    }
}
