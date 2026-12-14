package com.example.carrental.dto;

public record LoginResponse(Integer userId, String username, String role, Integer customerId) {}