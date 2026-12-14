package com.example.carrental.dto;

public record RegisterRequest(
        String username,
        String password,
        String fullName,
        String email,
        String phone,
        String driverLicenseNo
) {}