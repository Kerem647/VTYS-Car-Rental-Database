package com.example.carrental.controller;

import com.example.carrental.dto.CheckoutDtos.CheckoutRequest;
import com.example.carrental.dto.CheckoutDtos.CheckoutResult;
import com.example.carrental.dto.CheckoutDtos.Quote;
import com.example.carrental.dto.CheckoutDtos.QuoteRequest;
import com.example.carrental.service.CheckoutService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/checkout")
@CrossOrigin(origins = "*")
public class CheckoutController {

    private final CheckoutService checkoutService;

    public CheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @PostMapping("/quote")
    public Quote quote(@RequestBody QuoteRequest req) {
        return checkoutService.quote(req);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CheckoutResult checkout(@RequestBody CheckoutRequest req) {
        return checkoutService.checkout(req);
    }
}
