package com.appsocial.domain.model;

import java.util.Collections;
import java.util.List;

/**
 * Cursor-based paginated result container (Table 4.5).
 */
public final class Page<T> {

    private final List<T> items;
    private final String nextCursor;
    private final boolean hasMore;

    public Page(List<T> items, String nextCursor, boolean hasMore) {
        this.items = items != null ? Collections.unmodifiableList(items) : Collections.emptyList();
        this.nextCursor = nextCursor;
        this.hasMore = hasMore;
    }

    public List<T> getItems() { return items; }
    public String getNextCursor() { return nextCursor; }
    public boolean hasMore() { return hasMore; }
}
