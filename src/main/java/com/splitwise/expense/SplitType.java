package com.splitwise.expense;

public enum SplitType {
    /** Everyone listed pays an equal share. */
    EQUAL,
    /** Each participant's `value` is the exact amount they owe. */
    EXACT,
    /** Each participant's `value` is their percentage; must total 100. */
    PERCENT
}
