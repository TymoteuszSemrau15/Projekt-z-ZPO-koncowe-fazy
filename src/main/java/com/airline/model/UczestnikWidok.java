package com.airline.model;

public record UczestnikWidok(
        Long userId,
        String username,
        String role,
        String statusObecnosci,
        boolean zgodaDostarczona
) {}