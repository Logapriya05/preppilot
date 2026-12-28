package com.preppilot.catalog.domain;

/**
 * How much a question matters. Plans always hold the MUST questions and add SHOULD ones when there is time. EXTRA ones
 * are only for choosing by hand.
 */
public enum Priority {
    MUST,
    SHOULD,
    EXTRA
}
