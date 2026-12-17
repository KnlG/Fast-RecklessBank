package com.fastreckless.bank.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateAccountRequest(

        @NotBlank(message = "Name must not be empty")
        @Size(max = 120, message = "Name is too long")
        String name

) {}