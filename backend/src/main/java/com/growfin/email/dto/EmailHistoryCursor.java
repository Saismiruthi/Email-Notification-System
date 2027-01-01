
package com.growfin.email.dto;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;

public record EmailHistoryCursor(
        LocalDateTime createdAt,
        Long id
) {
    public String encode() {
        String value = createdAt + "|" + id;

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    public static EmailHistoryCursor decode(String value) {
        try {
            String decoded = new String(
                    Base64.getUrlDecoder().decode(value),
                    StandardCharsets.UTF_8
            );

            String[] parts = decoded.split("\\|", -1);

            if (parts.length != 2) {
                throw new IllegalArgumentException();
            }

            LocalDateTime createdAt = LocalDateTime.parse(parts[0]);
            Long id = Long.parseLong(parts[1]);

            if (id <= 0) {
                throw new IllegalArgumentException();
            }

            return new EmailHistoryCursor(createdAt, id);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Invalid email history cursor");
        }
    }
}
