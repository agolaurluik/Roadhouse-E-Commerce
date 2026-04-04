import { useEffect, useState } from "react";
import { useLocation } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { fetchOrderDetail, trackOrder } from "../api/api";
import "./CheckoutConfirmation.css";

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

export function CheckoutConfirmation() {
  const { isAuthenticated } = useAuth();
  const location = useLocation();
  const params = new URLSearchParams(location.search);
  const orderNumber = params.get("orderNumber");
  const email = params.get("email");
  const orderId = params.get("orderId");

  const [order, setOrder] = useState<any>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    async function loadOrder() {
      try {
        if (isAuthenticated && orderId) {
          setOrder(await fetchOrderDetail(Number(orderId)));
          return;
        }
        if (orderNumber && email) {
          setOrder(await trackOrder(orderNumber, email));
        }
      } catch (err: any) {
        setError(err.message);
      }
    }
    loadOrder();
  }, [isAuthenticated, orderId, orderNumber, email]);

  if (error) {
    return <div className="confirmation-container">{error}</div>;
  }

  if (!order) {
    return <div className="confirmation-container">Loading confirmation...</div>;
  }

  return (
    <div className="confirmation-container">
      <div className="confirmation-card">
        <h1>Order confirmed</h1>
        <p className="confirmation-number">Order #{order.orderNumber}</p>
        <p>Status: {order.status}</p>

        {isTrackableStatus(order.status) && (
          <OrderStatusTracker status={order.status} />
        )}

        <div className="confirmation-section">
          <h2>Shipping</h2>
          <p>{order.shippingOptionName} - {order.shippingEta}</p>
          <p>{order.shippingAddress?.line1}</p>
          {order.shippingAddress?.line2 && <p>{order.shippingAddress.line2}</p>}
          <p>{order.shippingAddress?.postalCode} {order.shippingAddress?.city}</p>
          <p>{order.shippingAddress?.region}, {order.shippingAddress?.country}</p>
        </div>

        <div className="confirmation-section">
          <h2>Items</h2>
          {order.items?.map((item: any) => (
            <div key={item.id} className="confirmation-item">
              <span>{item.productName}</span>
              <span>{item.quantity} x {item.unitPrice.toFixed(2)} EUR</span>
            </div>
          ))}
          <div className="confirmation-total">
            <span>Total</span>
            <strong>{order.total.toFixed(2)} EUR</strong>
          </div>
        </div>
      </div>
    </div>
  );
}
