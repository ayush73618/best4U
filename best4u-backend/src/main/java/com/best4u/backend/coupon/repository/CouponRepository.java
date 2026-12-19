package com.best4u.backend.coupon.repository;

import com.best4u.backend.coupon.entity.Coupon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CouponRepository extends JpaRepository<Coupon, Long> {
    Optional<Coupon> findByCode(String code);
    boolean existsByCode(String code);
    List<Coupon> findBySellerIdOrderByIdDesc(Long sellerId);
    List<Coupon> findBySellerIdIsNullOrderByIdDesc();

    @Modifying
    @Query("UPDATE Coupon c SET c.usedCount = c.usedCount + 1 WHERE c.code = :code")
    void incrementUsed(@Param("code") String code);
}
