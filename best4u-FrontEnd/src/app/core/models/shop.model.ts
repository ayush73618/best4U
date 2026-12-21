export interface Category {
  id: number;
  name: string;
  slug: string;
}

// A seller-defined option of a product (e.g. "M / Red") with its own price
// and stock. price = what the customer pays; listPrice = before the sale.
export interface ProductVariant {
  id: number;
  name: string;
  price: number;
  listPrice: number;
  stockQuantity: number;
  inStock: boolean;
}

export interface Product {
  id: number;
  name: string;
  description: string | null;
  // What the customer pays (after any sale discount); "from" price when the
  // product has variants.
  price: number;
  listPrice: number;
  discountPercent: number;
  // Tax added on top at checkout, in percent (0 = none).
  taxPercent: number;
  variants: ProductVariant[];
  categoryId: number;
  stockQuantity: number;
  inStock: boolean;
  imageUrls: string[];
  imageUrl: string | null;
  status: "PENDING_REVIEW" | "APPROVED" | "REJECTED";
  sellerName: string | null;
  averageRating: number;
  reviewCount: number;
}

export interface CartItem {
  id: number;
  productId: number;
  variantId: number | null;
  variantName: string | null;
  productName: string;
  unitPrice: number;
  listPrice: number;
  taxPercent: number;
  quantity: number;
  lineTotal: number;
  imageUrl: string | null;
  sellerId: number | null;
  sellerName: string | null;
}

// One seller's share of the cart, with its own delivery terms.
export interface DeliveryGroup {
  sellerId: number | null;
  sellerName: string | null;
  itemIds: number[];
  subtotal: number;
  deliveryFee: number;
  freeDeliveryThreshold: number | null;
  amountToFreeDelivery: number | null;
  minDays: number | null;
  maxDays: number | null;
}

// total = subtotal - discount + tax + deliveryFee. subtotal is at sale
// prices, before any coupon.
export interface CartSummary {
  subtotal: number;
  discount: number;
  tax: number;
  deliveryFee: number;
  total: number;
  couponCode: string | null;
  couponError: string | null;
  etaMinDays: number | null;
  etaMaxDays: number | null;
  groups: DeliveryGroup[];
}

export interface DeliverySettings {
  deliveryFee: number;
  freeDeliveryThreshold: number | null;
  minDays: number | null;
  maxDays: number | null;
  defaultTaxPercent: number | null;
}

export interface Coupon {
  id: number;
  code: string;
  type: "PERCENT" | "FLAT";
  value: number;
  minOrderAmount: number | null;
  maxDiscount: number | null;
  expiresAt: string | null;
  usageLimit: number | null;
  usedCount: number;
  active: boolean;
}

export interface OrderItem {
  productId: number;
  variantName: string | null;
  productName: string;
  quantity: number;
  priceAtPurchase: number;
  imageUrl: string | null;
}

export interface CheckoutResponse {
  orderId: number;
  razorpayOrderId: string;
  razorpayKeyId: string;
  amount: number;
}

export type OrderStatus =
  | "PENDING"
  | "PAID"
  | "FAILED"
  | "CANCELLED"
  | "SHIPPED"
  | "DELIVERED"
  | "REFUND_REQUIRED"
  | "REFUNDED";

export interface Order {
  id: number;
  status: OrderStatus;
  totalAmount: number;
  subtotal: number;
  discountAmount: number;
  taxAmount: number;
  couponCode: string | null;
  deliveryFee: number;
  etaMinDays: number | null;
  etaMaxDays: number | null;
  items: OrderItem[];
  createdAt: string;
  shippingAddress?: ShippingAddress | null;
}

export interface Review {
  id: number;
  rating: number;
  comment: string | null;
  reviewerName: string;
  createdAt: string;
}

export interface ProductRating {
  averageRating: number;
  reviewCount: number;
  canReview: boolean;
}

export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

/** A delivery address saved to the signed-in user's account. */
export interface Address {
  id: number;
  fullName: string;
  phone: string;
  line1: string;
  line2: string | null;
  city: string;
  state: string;
  pincode: string;
  isDefault: boolean;
}

export type AddressInput = Omit<Address, 'id' | 'isDefault'>;

/** The address copied onto an order when it was placed (null on older orders). */
export interface ShippingAddress {
  fullName: string;
  phone: string;
  line1: string;
  line2: string | null;
  city: string;
  state: string;
  pincode: string;
}
