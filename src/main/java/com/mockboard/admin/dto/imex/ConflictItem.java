package com.mockboard.admin.dto.imex;

import java.util.UUID;

/**
 * One merge conflict row for preview (D-06, D-07, D-15). {@code conflictKey} is stable for
 * {@link Resolution} matching; {@code defaultAction} defaults to {@link ConflictAction#OVERWRITE}.
 */
public record ConflictItem(
        ConflictType type,
        String method,
        String path,
        UUID localId,
        UUID incomingId,
        ConflictAction defaultAction,
        String conflictKey) {

    public ConflictItem {
        if (defaultAction == null) {
            defaultAction = ConflictAction.OVERWRITE;
        }
    }
}
