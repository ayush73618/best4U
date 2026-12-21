package com.best4u.backend.address.service;

import com.best4u.backend.address.dto.AddressRequest;
import com.best4u.backend.address.dto.AddressResponse;
import com.best4u.backend.address.entity.Address;
import com.best4u.backend.address.repository.AddressRepository;
import com.best4u.backend.common.ApiException;
import com.best4u.backend.order.dto.ShippingAddress;
import com.best4u.backend.security.AuthUtil;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

/** A shopper's saved delivery addresses. Every method works only on the signed-in user's own rows. */
@Service
public class AddressService {
    static final int MAX_ADDRESSES = 10;
    private static final Pattern MOBILE = Pattern.compile("^[6-9][0-9]{9}$");

    private final AddressRepository repository;

    public AddressService(AddressRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> list() {
        return repository.findByUserIdOrderByDefaultAddressDescCreatedAtDesc(AuthUtil.currentUserId())
                .stream().map(AddressService::toResponse).toList();
    }

    @Transactional
    public AddressResponse create(AddressRequest request) {
        Long userId = AuthUtil.currentUserId();
        if (repository.countByUserId(userId) >= MAX_ADDRESSES) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "You can save up to " + MAX_ADDRESSES + " addresses. Delete one to add another.");
        }
        Address a = new Address();
        a.setUserId(userId);
        apply(a, request);
        // The first address is the default automatically.
        boolean makeDefault = Boolean.TRUE.equals(request.getMakeDefault()) || repository.countByUserId(userId) == 0;
        if (makeDefault) clearDefault(userId);
        a.setDefaultAddress(makeDefault);
        return toResponse(repository.save(a));
    }

    @Transactional
    public AddressResponse update(Long id, AddressRequest request) {
        Long userId = AuthUtil.currentUserId();
        Address a = owned(id, userId);
        apply(a, request);
        if (Boolean.TRUE.equals(request.getMakeDefault()) && !a.isDefaultAddress()) {
            clearDefault(userId);
            a.setDefaultAddress(true);
        }
        return toResponse(repository.save(a));
    }

    @Transactional
    public AddressResponse setDefault(Long id) {
        Long userId = AuthUtil.currentUserId();
        Address a = owned(id, userId);
        if (!a.isDefaultAddress()) {
            clearDefault(userId);
            a.setDefaultAddress(true);
            repository.save(a);
        }
        return toResponse(a);
    }

    @Transactional
    public void delete(Long id) {
        Long userId = AuthUtil.currentUserId();
        Address a = owned(id, userId);
        boolean wasDefault = a.isDefaultAddress();
        repository.delete(a);
        repository.flush();
        if (wasDefault) {
            // Promote the newest remaining address so the shopper always has a default.
            repository.findByUserIdOrderByDefaultAddressDescCreatedAtDesc(userId).stream().findFirst()
                    .ifPresent(next -> { next.setDefaultAddress(true); repository.save(next); });
        }
    }

    /** Used by checkout: the address must exist and belong to this user; a copy goes onto the order. */
    @Transactional(readOnly = true)
    public ShippingAddress snapshotFor(Long userId, Long addressId) {
        if (addressId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please choose a delivery address.");
        }
        Address a = repository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "That delivery address was not found."));
        return ShippingAddress.builder()
                .fullName(a.getFullName()).phone(a.getPhone())
                .line1(a.getLine1()).line2(a.getLine2())
                .city(a.getCity()).state(a.getState()).pincode(a.getPincode())
                .build();
    }

    /** "98765 43210", "+91-9876543210", "09876543210" all become "9876543210"; anything else is rejected. */
    static String normalisePhone(String raw) {
        String digits = raw == null ? "" : raw.replaceAll("[^0-9]", "");
        if (digits.length() == 12 && digits.startsWith("91")) digits = digits.substring(2);
        else if (digits.length() == 11 && digits.startsWith("0")) digits = digits.substring(1);
        if (!MOBILE.matcher(digits).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid 10-digit mobile number.");
        }
        return digits;
    }

    private void apply(Address a, AddressRequest r) {
        a.setLabel(blankToNull(r.getLabel()));
        a.setFullName(r.getFullName().trim());
        a.setPhone(normalisePhone(r.getPhone()));
        a.setLine1(r.getLine1().trim());
        a.setLine2(blankToNull(r.getLine2()));
        a.setCity(r.getCity().trim());
        a.setState(r.getState().trim());
        a.setPincode(r.getPincode().trim());
    }

    private void clearDefault(Long userId) {
        repository.findFirstByUserIdAndDefaultAddressTrue(userId).ifPresent(old -> {
            old.setDefaultAddress(false);
            repository.saveAndFlush(old); // flush first so the one-default unique index is never violated
        });
    }

    private Address owned(Long id, Long userId) {
        // 404 for both "missing" and "someone else's", so ids are not revealed.
        return repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Address not found."));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    static AddressResponse toResponse(Address a) {
        return AddressResponse.builder()
                .id(a.getId()).label(a.getLabel()).fullName(a.getFullName()).phone(a.getPhone())
                .line1(a.getLine1()).line2(a.getLine2()).city(a.getCity()).state(a.getState())
                .pincode(a.getPincode()).defaultAddress(a.isDefaultAddress())
                .build();
    }
}
