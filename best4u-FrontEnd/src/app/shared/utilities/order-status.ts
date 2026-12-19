// Customer-facing wording for order statuses, shared by the orders list
// and the order details page.
const STATUS_LABELS: Record<string, string> = {
  PENDING: "Payment pending",
  PAID: "Order confirmed",
  FAILED: "Payment failed",
  CANCELLED: "Cancelled",
  SHIPPED: "Shipped",
  DELIVERED: "Delivered",
  REFUND_REQUIRED: "Refund in progress",
  REFUNDED: "Refunded",
};

export function statusLabel(status: string): string {
  return STATUS_LABELS[status] ?? status;
}
