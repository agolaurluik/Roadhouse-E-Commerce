import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { fetchOrders, cancelOrder, type PaginatedOrderResponse } from "../api/api";
import { useAuth } from "../context/AuthContext";
import "./OrderHistory.css";

function formatDate(value?: string) {
  if (!value) return "";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return new Intl.DateTimeFormat("en-GB", {
    year: "numeric",
    month: "short",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
  }).format(date);
}

function formatMoney(amount?: number, currency?: string) {
  if (amount === undefined || amount === null) return "";
  const code = currency || "EUR";
  return new Intl.NumberFormat("en-GB", {
    style: "currency",
    currency: code,
  }).format(amount);
}

const ORDER_STATUSES = [
  { value: "", label: "All Statuses" },
  { value: "PENDING_PAYMENT", label: "Pending Payment" },
  { value: "PAYMENT_SUCCESSFUL", label: "Payment Successful" },
  { value: "PAYMENT_FAILED", label: "Payment Failed" },
  { value: "PROCESSING", label: "Processing" },
  { value: "SHIPPED", label: "Shipped" },
  { value: "DELIVERED", label: "Delivered" },
  { value: "CANCELLED", label: "Cancelled" },
  { value: "REFUNDED", label: "Refunded" },
];

const TRACKING_STEPS = [
  { key: "PROCESSING", label: "We're preparing your order" },
  { key: "SHIPPED", label: "Your package is on the way" },
  { key: "DELIVERED", label: "Delivered successfully" },
];

function getTrackingStep(status: string): number {
  if (status === "DELIVERED") return 3;
  if (status === "SHIPPED") return 2;
  if (status === "PROCESSING" || status === "PAYMENT_SUCCESSFUL") return 1;
  return 0;
}

function isTrackableStatus(status: string): boolean {
  return ["PAYMENT_SUCCESSFUL", "PROCESSING", "SHIPPED", "DELIVERED"].includes(status);
}

function isCancellableStatus(status: string): boolean {
  return ["PENDING_PAYMENT", "PAYMENT_SUCCESSFUL"].includes(status);
}

function OrderStatusTracker({ status }: { status: string }) {
  const currentStep = getTrackingStep(status);

  return (
    <div className="order-tracker">
      <div className="order-tracker-steps">
        {TRACKING_STEPS.map((step, index) => {
          const stepNumber = index + 1;
          const isCompleted = currentStep >= stepNumber;
          const isActive = currentStep === stepNumber;

          return (
            <div
              key={step.key}
              className={`order-tracker-step ${isCompleted ? "completed" : ""} ${isActive ? "active" : ""}`}
            >
              <div className="order-tracker-indicator">
                <div className="order-tracker-circle">
                  {isCompleted ? (
                    <svg width="14" height="14" viewBox="0 0 14 14" fill="none">
                      <path d="M2.5 7L5.5 10L11.5 4" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
                    </svg>
                  ) : (
                    <span>{stepNumber}</span>
                  )}
                </div>
                {index < TRACKING_STEPS.length - 1 && (
                  <div className={`order-tracker-line ${currentStep > stepNumber ? "completed" : ""}`} />
                )}
              </div>
              <span className="order-tracker-label">{step.label}</span>
            </div>
          );
        })}
      </div>
    </div>
  );
}

export function OrderHistory() {
  const { isAuthenticated } = useAuth();
  const [paginatedData, setPaginatedData] = useState<PaginatedOrderResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [cancellingOrderId, setCancellingOrderId] = useState<number | null>(null);

  // Filter and pagination state
  const [status, setStatus] = useState<string>("");
  const [fromDate, setFromDate] = useState<string>("");
  const [toDate, setToDate] = useState<string>("");
  const [sortOrder, setSortOrder] = useState<"desc" | "asc">("desc");
  const [currentPage, setCurrentPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);

  const handleCancelOrder = async (orderId: number) => {
    if (!window.confirm("Are you sure you want to cancel this order? A refund will be processed.")) {
      return;
    }

    setCancellingOrderId(orderId);
    setError(null);

    try {
      await cancelOrder(orderId);
      // Refresh the orders list after successful cancellation
      const from = fromDate ? new Date(fromDate).toISOString() : undefined;
      const to = toDate ? new Date(toDate).toISOString() : undefined;
      const data = await fetchOrders({
        status: status || undefined,
        from,
        to,
        page: currentPage,
        size: pageSize,
        sort: `createdAt,${sortOrder}`,
      });
      setPaginatedData(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to cancel order");
    } finally {
      setCancellingOrderId(null);
    }
  };

  useEffect(() => {
    if (!isAuthenticated) return;
    
    setLoading(true);
    setError(null);

    const from = fromDate ? new Date(fromDate).toISOString() : undefined;
    const to = toDate ? new Date(toDate).toISOString() : undefined;

    fetchOrders({
      status: status || undefined,
      from,
      to,
      page: currentPage,
      size: pageSize,
      sort: `createdAt,${sortOrder}`,
    })
      .then(setPaginatedData)
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
  }, [isAuthenticated, status, fromDate, toDate, sortOrder, currentPage, pageSize]);

  const handleFilterReset = () => {
    setStatus("");
    setFromDate("");
    setToDate("");
    setSortOrder("desc");
    setCurrentPage(0);
  };

  const content = useMemo(() => {
    if (!isAuthenticated) {
      return (
        <div className="order-empty">
          <p>Please log in to view your orders.</p>
        </div>
      );
    }

    if (loading) {
      return <div className="order-empty">Loading orders...</div>;
    }

    if (error) {
      return <div className="order-error">{error}</div>;
    }

    if (!paginatedData || paginatedData.content.length === 0) {
      return (
        <div className="order-empty">
          <p>No orders yet.</p>
          <Link to="/products" className="order-link">Continue shopping</Link>
        </div>
      );
    }

    return (
      <>
        <div className="order-list">
          {paginatedData.content.map((order) => (
            <article key={order.id} className="order-card">
              <div className="order-card-header">
                <div>
                  <h2>Order #{order.orderNumber}</h2>
                  <p className="order-meta">
                    {formatDate(order.createdAt)}
                    {order.status ? ` • ${order.status}` : ""}
                  </p>
                </div>
                <div className="order-total">
                  {formatMoney(order.total, order.currency)}
                </div>
              </div>

              <div className="order-items">
                {order.items?.map((item) => (
                  <div key={item.id ?? `${order.id}-${item.productName}`} className="order-item">
                    <span>{item.productName}</span>
                    <span>{item.quantity} x {item.unitPrice.toFixed(2)} {order.currency || "EUR"}</span>
                  </div>
                ))}
              </div>

              {isTrackableStatus(order.status) && (
                <OrderStatusTracker status={order.status} />
              )}

              <div className="order-actions">
                <Link
                  to={`/checkout/confirmation?orderId=${order.id}&orderNumber=${order.orderNumber}&email=${encodeURIComponent(order.email)}`}
                  className="order-details"
                >
                  View details
                </Link>
                {isCancellableStatus(order.status) && (
                  <button
                    onClick={() => handleCancelOrder(order.id)}
                    disabled={cancellingOrderId === order.id}
                    className="order-cancel-btn"
                  >
                    {cancellingOrderId === order.id ? "Cancelling..." : "Cancel order"}
                  </button>
                )}
              </div>
            </article>
          ))}
        </div>
        
        {paginatedData.totalPages > 1 && (
          <div className="order-pagination">
            <button
              className="pagination-btn"
              disabled={paginatedData.isFirst}
              onClick={() => setCurrentPage(0)}
            >
              First
            </button>
            <button
              className="pagination-btn"
              disabled={paginatedData.isFirst}
              onClick={() => setCurrentPage(currentPage - 1)}
            >
              Previous
            </button>
            
            <span className="pagination-info">
              Page {paginatedData.page + 1} of {paginatedData.totalPages}
            </span>
            
            <button
              className="pagination-btn"
              disabled={paginatedData.isLast}
              onClick={() => setCurrentPage(currentPage + 1)}
            >
              Next
            </button>
            <button
              className="pagination-btn"
              disabled={paginatedData.isLast}
              onClick={() => setCurrentPage(paginatedData.totalPages - 1)}
            >
              Last
            </button>
          </div>
        )}
      </>
    );
  }, [error, isAuthenticated, loading, paginatedData, currentPage]);

  return (
    <div className="order-history-page">
      <div className="order-history-header">
        <h1>Order history</h1>
      </div>

      <div className="order-filters">
        <div className="filter-group">
          <label htmlFor="status-filter">Status:</label>
          <select
            id="status-filter"
            value={status}
            onChange={(e) => {
              setStatus(e.target.value);
              setCurrentPage(0);
            }}
          >
            {ORDER_STATUSES.map((s) => (
              <option key={s.value} value={s.value}>
                {s.label}
              </option>
            ))}
          </select>
        </div>

        <div className="filter-group">
          <label htmlFor="from-date">From:</label>
          <input
            id="from-date"
            type="date"
            value={fromDate}
            onChange={(e) => {
              setFromDate(e.target.value);
              setCurrentPage(0);
            }}
          />
        </div>

        <div className="filter-group">
          <label htmlFor="to-date">To:</label>
          <input
            id="to-date"
            type="date"
            value={toDate}
            onChange={(e) => {
              setToDate(e.target.value);
              setCurrentPage(0);
            }}
          />
        </div>

        <div className="filter-group">
          <label htmlFor="sort-order">Sort:</label>
          <select
            id="sort-order"
            value={sortOrder}
            onChange={(e) => {
              setSortOrder(e.target.value as "asc" | "desc");
              setCurrentPage(0);
            }}
          >
            <option value="desc">Newest first</option>
            <option value="asc">Oldest first</option>
          </select>
        </div>

        <div className="filter-group">
          <label htmlFor="page-size">Items per page:</label>
          <select
            id="page-size"
            value={pageSize}
            onChange={(e) => {
              setPageSize(parseInt(e.target.value));
              setCurrentPage(0);
            }}
          >
            <option value="5">5</option>
            <option value="10">10</option>
            <option value="20">20</option>
            <option value="50">50</option>
          </select>
        </div>

        <button className="filter-reset-btn" onClick={handleFilterReset}>
          Reset Filters
        </button>
      </div>

      {content}
    </div>
  );
}
