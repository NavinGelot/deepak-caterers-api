package com.deepakcaterers.api.order;

/** Draft → Quoted (menu sent) → Confirmed → Completed; or Cancelled. */
public enum OrderStatus {
    DRAFT, QUOTED, CONFIRMED, COMPLETED, CANCELLED;

    /** Only orders that never went anywhere may be deleted; others are cancelled instead. */
    public boolean deletable() {
        return this == DRAFT || this == CANCELLED;
    }
}
