package com.best4u.backend.address;

import com.best4u.backend.address.dto.AddressRequest;
import com.best4u.backend.address.entity.Address;
import com.best4u.backend.address.repository.AddressRepository;
import com.best4u.backend.address.service.AddressService;
import com.best4u.backend.common.ApiException;
import com.best4u.backend.security.AuthUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AddressServiceTest {
    final AddressRepository repo = mock(AddressRepository.class);
    final AddressService service = new AddressService(repo);
    MockedStatic<AuthUtil> auth;

    @BeforeEach void setUp() {
        auth = mockStatic(AuthUtil.class);
        auth.when(AuthUtil::currentUserId).thenReturn(7L);
        when(repo.save(any(Address.class))).thenAnswer(i -> i.getArgument(0));
    }
    @AfterEach void tearDown() { auth.close(); }

    AddressRequest valid() {
        var r = new AddressRequest();
        r.setFullName("Asha Rao"); r.setPhone("+91 98765-43210");
        r.setLine1("12 MG Road"); r.setCity("Pune"); r.setState("Maharashtra"); r.setPincode("411001");
        return r;
    }

    @Test void phoneNumbersAreNormalisedToTenDigits() {
        assertEquals("9876543210", service.create(valid()).getPhone());
    }
    @Test void invalidPhoneIsRejected() {
        var r = valid(); r.setPhone("12345");
        assertThrows(ApiException.class, () -> service.create(r));
        var r2 = valid(); r2.setPhone("5876543210"); // Indian mobiles start with 6-9
        assertThrows(ApiException.class, () -> service.create(r2));
    }
    @Test void firstAddressBecomesTheDefault() {
        when(repo.countByUserId(7L)).thenReturn(0L);
        assertTrue(service.create(valid()).isDefaultAddress());
    }
    @Test void laterAddressIsNotDefaultUnlessAsked() {
        when(repo.countByUserId(7L)).thenReturn(2L);
        assertFalse(service.create(valid()).isDefaultAddress());
    }
    @Test void nobodyCanSaveMoreThanTenAddresses() {
        when(repo.countByUserId(7L)).thenReturn(10L);
        assertThrows(ApiException.class, () -> service.create(valid()));
        verify(repo, never()).save(any());
    }
    @Test void anotherUsersAddressCannotBeUsedAtCheckout() {
        when(repo.findByIdAndUserId(5L, 7L)).thenReturn(Optional.empty());
        assertThrows(ApiException.class, () -> service.snapshotFor(7L, 5L));
    }
    @Test void checkoutWithoutAnAddressIsRefused() {
        assertThrows(ApiException.class, () -> service.snapshotFor(7L, null));
    }
    @Test void checkoutCopiesTheAddress() {
        var a = new Address();
        a.setFullName("Asha Rao"); a.setPhone("9876543210"); a.setLine1("12 MG Road");
        a.setCity("Pune"); a.setState("Maharashtra"); a.setPincode("411001");
        when(repo.findByIdAndUserId(5L, 7L)).thenReturn(Optional.of(a));
        var snap = service.snapshotFor(7L, 5L);
        assertEquals("Pune", snap.getCity());
        assertEquals("411001", snap.getPincode());
    }
}
