
package com.growfin.email.dto;

import java.util.List;

public record EmailHistoryCursorResponse(
        List<EmailHistoryResponse> content,
        String nextCursor,
        boolean hasNext
) {
}
