package app.web.dto;

import jakarta.validation.constraints.NotNull;

public record TransferRequest(
        @NotNull(message = "поле fromSessionId обязательно") Integer fromSessionId,
        @NotNull(message = "поле toSessionId обязательно") Integer toSessionId) {
}
