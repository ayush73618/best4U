package com.best4u.backend.address.controller;

import com.best4u.backend.address.dto.AddressRequest;
import com.best4u.backend.address.dto.AddressResponse;
import com.best4u.backend.address.service.AddressService;
import com.best4u.backend.common.Best4UResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Saved delivery addresses of the signed-in user (any authenticated account). */
@RestController
@RequestMapping("/addresses")
public class AddressController {
    private final AddressService service;

    public AddressController(AddressService service) {
        this.service = service;
    }

    @GetMapping
    public Best4UResponse<List<AddressResponse>> list() {
        return Best4UResponse.ok(service.list());
    }

    @PostMapping
    public Best4UResponse<AddressResponse> create(@Valid @RequestBody AddressRequest request) {
        return Best4UResponse.ok("Address saved.", service.create(request));
    }

    @PutMapping("/{id}")
    public Best4UResponse<AddressResponse> update(@PathVariable Long id, @Valid @RequestBody AddressRequest request) {
        return Best4UResponse.ok("Address updated.", service.update(id, request));
    }

    @PutMapping("/{id}/default")
    public Best4UResponse<AddressResponse> makeDefault(@PathVariable Long id) {
        return Best4UResponse.ok("Default address changed.", service.setDefault(id));
    }

    @DeleteMapping("/{id}")
    public Best4UResponse<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return Best4UResponse.ok("Address deleted.", null);
    }
}
