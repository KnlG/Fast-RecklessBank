package com.fastreckless.bank.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record AmountRequest(

        @NotBlank(message = "Amount is required")
        @Pattern(
                regexp = "[1-9][0-9]{0,18}",
                message = "Amount must be positive integer cents"
        )
        String amount

) {}