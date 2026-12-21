package com.best4u.backend.product.service.impl;

import java.math.BigDecimal;

import com.best4u.backend.common.ApiException;
import com.best4u.backend.delivery.service.TaxRateService;
import com.best4u.backend.pricing.PriceMath;
import com.best4u.backend.product.dto.VariantRequest;
import com.best4u.backend.product.dto.VariantResponse;
import com.best4u.backend.product.entity.ProductVariant;
import com.best4u.backend.product.repository.ProductVariantRepository;
import com.best4u.backend.product.dto.ProductMapper;
import com.best4u.backend.product.dto.ProductRequest;
import com.best4u.backend.product.dto.ProductResponse;
import com.best4u.backend.product.dto.ProductUpdateRequest;
import com.best4u.backend.product.entity.Product;
import com.best4u.backend.product.entity.ProductStatus;
import com.best4u.backend.product.repository.ProductRepository;
import com.best4u.backend.product.service.ProductService;
import com.best4u.backend.product.specification.ProductSpecifications;
import com.best4u.backend.review.repository.ReviewRepository;
import com.best4u.backend.security.AuthUtil;
import com.best4u.backend.storage.ImageStorageService;
import com.best4u.backend.user.entity.SellerStatus;
import com.best4u.backend.user.entity.User;
import com.best4u.backend.user.repository.SellerProfileRepository;
import com.best4u.backend.user.repository.UserRepository;

import java.io.IOException;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProductServiceImpl implements ProductService {

	 private final ProductRepository productRepository;
	    private final UserRepository userRepository;
	    private final ImageStorageService imageStorageService;
	    private final SellerProfileRepository sellerProfileRepository;

	    private final ReviewRepository reviewRepository;
	    private final ProductVariantRepository variantRepository;
	    private final TaxRateService taxRateService;

	    public ProductServiceImpl(ProductRepository productRepository,
	                               UserRepository userRepository,
	                               ImageStorageService imageStorageService,
	                               SellerProfileRepository sellerProfileRepository,
	                               ReviewRepository reviewRepository,
	                               ProductVariantRepository variantRepository,
	                               TaxRateService taxRateService) {
	        this.variantRepository = variantRepository;
	        this.taxRateService = taxRateService;
	        this.productRepository = productRepository;
	        this.userRepository = userRepository;
	        this.imageStorageService = imageStorageService;
	        this.sellerProfileRepository = sellerProfileRepository;
	        this.reviewRepository = reviewRepository;
	    }

	    @Override
	    public Page<ProductResponse> listAll(Long categoryId, String search, Pageable pageable) {
	        return listAll(categoryId, search, null, null, null, null, pageable);
	    }

	    @Override
	    public Page<ProductResponse> listAll(Long categoryId, String search, java.math.BigDecimal minPrice,
	            java.math.BigDecimal maxPrice, Boolean inStock, Boolean onSale, Pageable pageable) {
	        var spec = ProductSpecifications.belongsToCategory(categoryId)
	                .and(ProductSpecifications.nameOrDescriptionContains(search))
	                .and(ProductSpecifications.priceBetween(minPrice, maxPrice))
	                .and(ProductSpecifications.inStockOnly(inStock))
	                .and(ProductSpecifications.onSaleOnly(onSale))
	                .and(ProductSpecifications.isApproved());
	        return productRepository.findAll(spec, pageable).map(this::toResponse);
	    }

    @Override
    public ProductResponse getById(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found."));
        if (product.getStatus() != ProductStatus.APPROVED && !canSeeUnapproved(product)) {
            // 404, not 403: do not reveal that an unpublished product exists.
            throw new ApiException(HttpStatus.NOT_FOUND, "Product not found.");
        }
        return toResponse(product);
    }

    /** Pending/rejected listings are visible only to their seller and to admins. */
    private boolean canSeeUnapproved(Product product) {
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Long userId)) return false;
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return admin || userId.equals(product.getSellerId());
    }

    @Override
    @Transactional
    public ProductResponse create(ProductRequest request, List<MultipartFile> images) throws IOException {
        Long sellerId = AuthUtil.currentUserId();
        User seller = userRepository.findById(sellerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));

        if (seller.getSellerStatus() != SellerStatus.APPROVED) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You need to be an approved seller to list products.");
        }

        List<VariantRequest> variantRequests = request.getVariants() == null ? List.of() : request.getVariants();
        if (variantRequests.isEmpty()) {
            if (request.getPrice() == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Price is required.");
            }
            if (request.getStockQuantity() == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Stock quantity is required.");
            }
        }

        Product product = ProductMapper.toEntity(request);
        product.setImageUrls(imageStorageService.storeAll(images));
        product.setSellerId(sellerId);
        product.setStatus(ProductStatus.PENDING_REVIEW);
        product.setTaxPercent(request.getTaxPercent());
        product.setDiscountPercent(
                request.getDiscountPercent() != null && request.getDiscountPercent() > 0
                        ? request.getDiscountPercent() : null);
        if (!variantRequests.isEmpty()) {
            // Placeholders until the variants are saved and synced below.
            product.setPrice(variantRequests.get(0).getPrice());
            product.setStockQuantity(0);
        }
        product = productRepository.save(product);

        for (VariantRequest vr : variantRequests) {
            ProductVariant variant = new ProductVariant();
            variant.setProductId(product.getId());
            variant.setName(vr.getName().trim());
            variant.setPrice(vr.getPrice());
            variant.setStockQuantity(vr.getStockQuantity());
            variantRepository.save(variant);
        }
        if (!variantRequests.isEmpty()) {
            syncFromVariants(product);
            product = productRepository.save(product);
        }

        return toResponse(product);
    }

    // Keeps the product's own price/stock in step with its variants (lowest
    // price, total stock), for anything that reads the product row directly.
    private void syncFromVariants(Product product) {
        List<ProductVariant> variants = variantRepository.findByProductIdOrderByIdAsc(product.getId());
        if (variants.isEmpty()) return;
        product.setPrice(variants.stream().map(ProductVariant::getPrice).min(BigDecimal::compareTo).orElse(product.getPrice()));
        product.setStockQuantity(variants.stream().mapToInt(ProductVariant::getStockQuantity).sum());
    }

    @Override
    public Page<ProductResponse> listMine(Pageable pageable) {
        var spec = ProductSpecifications.belongsToSeller(AuthUtil.currentUserId());
        return productRepository.findAll(spec, pageable).map(this::toResponse);
    }

    @Override
    public Page<ProductResponse> listPendingReview(Pageable pageable) {
        var spec = ProductSpecifications.hasStatus(ProductStatus.PENDING_REVIEW);
        return productRepository.findAll(spec, pageable).map(this::toResponse);
    }

    @Override
    @Transactional
    public void approveProduct(Long id) {
        Product product = productById(id);
        product.setStatus(ProductStatus.APPROVED);
        productRepository.save(product);
    }

    @Override
    @Transactional
    public void rejectProduct(Long id) {
        Product product = productById(id);
        product.setStatus(ProductStatus.REJECTED);
        productRepository.save(product);
    }

    private Product productById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found."));
    }
    
    private String resolveSellerName(Long sellerId) {
        if (sellerId == null) return null;
        return sellerProfileRepository.findByUserId(sellerId)
                .map(p -> p.getShopName())
                .orElse(null);
    }
    
    @Override
    public List<ProductResponse> listRelated(Long productId, int limit) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found."));

        var spec = ProductSpecifications.belongsToCategory(product.getCategoryId())
                .and(ProductSpecifications.isApproved())
                .and((root, query, cb) -> cb.notEqual(root.get("id"), productId));

        return productRepository.findAll(spec, Pageable.ofSize(limit))
                .stream()
                .map(this::toResponse)
                .toList();
    }
    
    @Override
    @Transactional
    public ProductResponse updateMyListing(Long id, ProductUpdateRequest request) {
        Long sellerId = AuthUtil.currentUserId();
        var spec = ProductSpecifications.belongsToSeller(sellerId)
                .and((root, query, cb) -> cb.equal(root.get("id"), id));

        Product product = productRepository.findAll(spec)
                .stream()
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "Listing not found or not yours."));

        boolean contentChanged = false;
        boolean hasVariants = variantRepository.existsByProductId(product.getId());

        if (hasVariants && (request.getPrice() != null || request.getStockQuantity() != null)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "This product has options. Change price and stock on each option instead.");
        }
        if (request.getPrice() != null) {
            product.setPrice(request.getPrice());
        }
        if (request.getStockQuantity() != null) {
            product.setStockQuantity(request.getStockQuantity());
        }
        // 0 removes the sale discount.
        if (request.getDiscountPercent() != null) {
            product.setDiscountPercent(request.getDiscountPercent() > 0 ? request.getDiscountPercent() : null);
        }
        if (Boolean.TRUE.equals(request.getUseDefaultTax())) {
            product.setTaxPercent(null);
        } else if (request.getTaxPercent() != null) {
            product.setTaxPercent(request.getTaxPercent());
        }
        if (request.getVariants() != null) {
            for (ProductUpdateRequest.VariantUpdate update : request.getVariants()) {
                ProductVariant variant = variantRepository.findById(update.getId())
                        .filter(v -> v.getProductId().equals(product.getId()))
                        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Option not found on this listing."));
                if (update.getPrice() != null) variant.setPrice(update.getPrice());
                if (update.getStockQuantity() != null) variant.setStockQuantity(update.getStockQuantity());
                variantRepository.save(variant);
            }
            syncFromVariants(product);
        }
        if (request.getName() != null && !request.getName().isBlank()) {
            product.setName(request.getName());
            contentChanged = true;
        }
        if (request.getDescription() != null) {
            product.setDescription(request.getDescription());
            contentChanged = true;
        }

        // Content changes (name/description) go back to review.
        // Price/stock changes are operational and stay APPROVED.
        if (contentChanged && product.getStatus() == ProductStatus.APPROVED) {
            product.setStatus(ProductStatus.PENDING_REVIEW);
        }

        return toResponse(productRepository.save(product));
    }
    
    private ProductResponse toResponse(Product product) {
        String thumbnail = product.getImageUrls().isEmpty()
                ? null : product.getImageUrls().get(0);
        String sellerName = resolveSellerName(product.getSellerId());
        double avg = reviewRepository.findAverageRatingByProductId(product.getId()).orElse(0.0);
        long count = reviewRepository.countByProductId(product.getId());

        // With variants, price is "from" the cheapest one and stock is the
        // total across them; otherwise the product's own values apply.
        Double discount = product.getDiscountPercent();
        List<ProductVariant> variants = variantRepository.findByProductIdOrderByIdAsc(product.getId());
        BigDecimal listPrice = variants.isEmpty()
                ? product.getPrice()
                : variants.stream().map(ProductVariant::getPrice).min(BigDecimal::compareTo).orElse(product.getPrice());
        int stock = variants.isEmpty()
                ? product.getStockQuantity()
                : variants.stream().mapToInt(ProductVariant::getStockQuantity).sum();
        List<VariantResponse> variantResponses = variants.stream()
                .map(v -> new VariantResponse(v.getId(), v.getName(),
                        PriceMath.salePrice(v.getPrice(), discount), PriceMath.round2(v.getPrice()),
                        v.getStockQuantity(), v.getStockQuantity() > 0))
                .toList();

        return ProductResponse.builder()
                .id(product.getId())
                .name(product.getName())
                .description(product.getDescription())
                .price(PriceMath.salePrice(listPrice, discount))
                .listPrice(PriceMath.round2(listPrice))
                .discountPercent(discount == null ? 0.0 : discount)
                .taxPercent(taxRateService.resolve(product))
                .variants(variantResponses)
                .categoryId(product.getCategoryId())
                .stockQuantity(stock)
                .inStock(stock > 0)
                .imageUrls(product.getImageUrls())
                .imageUrl(thumbnail)
                .status(product.getStatus())
                .sellerName(sellerName)
                .averageRating(Math.round(avg * 10.0) / 10.0)
                .reviewCount(count)
                .build();
    }
}