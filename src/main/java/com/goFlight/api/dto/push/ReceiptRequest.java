package com.goFlight.api.dto.push;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 查询回执 */
public record ReceiptRequest(
        @NotEmpty(message = "ids 不能为空")
        @Size(max = 100)
        List<@NotBlank String> ids
) {
}
