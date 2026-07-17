import { useEffect, useMemo, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { loadStripe } from "@stripe/stripe-js";
import type { Stripe, StripeCardElement, StripeCardElementChangeEvent, StripeElements } from "@stripe/stripe-js";
import "./Checkout.css";

import {
  clearCart,
  confirmPayment,
  createCheckout,
  createStripeIntent,
  fetchCart,
  listShippingOptions,
    releaseCheckoutReservation,
  reserveCheckout,
} from "../api/api";

import type {
  CartResponse,
  CheckoutResponse,
  ShippingOptionResponse,
  StripeIntentResponse,
} from "../api/api";

const stripePromise = loadStripe(import.meta.env.VITE_STRIPE_PUBLISHABLE_KEY || "");

type Cart = CartResponse;
type ShippingOption = ShippingOptionResponse;

type Address = {
  line1: string;
  line2?: string;
  city: string;
  region: string;
  postalCode: string;
  country: string;
};

declare global {
  interface Window {
    InAadress?: new (options: Record<string, unknown>) => unknown;
  }
}

function CheckoutContent() {
  const { user, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const cardMountRef = useRef<HTMLDivElement | null>(null);
  const stripeRef = useRef<Stripe | null>(null);
  const elementsRef = useRef<StripeElements | null>(null);
  const cardRef = useRef<StripeCardElement | null>(null);
  const inadsInstanceRef = useRef<unknown>(null);

  const [cart, setCart] = useState<Cart | null>(null);
  const [shippingOptions, setShippingOptions] = useState<ShippingOption[]>([]);
  const [shippingId, setShippingId] = useState<string>("");
  const [isLoadingShipping, setIsLoadingShipping] = useState(true);
  const paymentProvider = "STRIPE" as const;
  const [error, setError] = useState<string | null>(null);
  const [addressWarning, setAddressWarning] = useState<string | null>(null);
  const [reservationExpiresAt, setReservationExpiresAt] = useState<string | null>(null);
  const [reservationNow, setReservationNow] = useState(Date.now());
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [cardComplete, setCardComplete] = useState(false);
  const [stripeReady, setStripeReady] = useState(false);
  const [showErrors, setShowErrors] = useState(false);
  const [touchedFields, setTouchedFields] = useState<Set<string>>(new Set());
  const [, setAddressSelected] = useState<boolean>(false);
  const [orderPlaced, setOrderPlaced] = useState(false);
  const [isCancelling, setIsCancelling] = useState(false);

  const [form, setForm] = useState({
    firstName: user?.firstName || "",
    lastName: user?.lastName || "",
    email: user?.email || "",
    phone: user?.phone || "",
    address: {
      line1: "",
      line2: "",
      city: "",
      region: "",
      postalCode: "",
      country: "EE",
    } as Address,
  });

  useEffect(() => {
    fetchCart(isAuthenticated)
      .then(setCart)
      .catch((err) => setError(err.message));
    listShippingOptions()
      .then((opts) => {
        setShippingOptions(opts);
        if (opts.length > 0) setShippingId(opts[0].id);
        setIsLoadingShipping(false);
      })
      .catch((err) => {
        setError(err.message);
        setIsLoadingShipping(false);
      });

    // Reserve stock when checkout page loads
    reserveCheckout(isAuthenticated)
      .then((res) => setReservationExpiresAt(res.expiresAt))
      .catch((err) => setError(err.message));
  }, [isAuthenticated]);

  // Release reservation when user navigates away from checkout (unless order was placed)
  useEffect(() => {
    return () => {
      if (!orderPlaced) {
        // Call release in a way that doesn't block unmounting
        releaseCheckoutReservation(isAuthenticated).catch((err: unknown) => {
          console.error("Failed to release checkout reservation:", err);
        });
      }
    };
  }, [isAuthenticated, orderPlaced]);

  // Update form when user data becomes available, otherwise the form fields would be empty when page is refreshed and user data is loaded asynchronously after restoring session from refresh token cookie
  useEffect(() => {
    if (user) {
      setForm((prev) => ({
        ...prev,
        firstName: user.firstName || prev.firstName,
        lastName: user.lastName || prev.lastName,
        email: user.email || prev.email,
        phone: user.phone || prev.phone,
      }));
    }
  }, [user]);

  useEffect(() => {
    if (!reservationExpiresAt) return;
    const interval = window.setInterval(() => {
      setReservationNow(Date.now());
    }, 1000);
    return () => window.clearInterval(interval);
  }, [reservationExpiresAt]);

  const reservationTimeLeft = useMemo(() => {
    if (!reservationExpiresAt) return null;
    const expiresAt = new Date(reservationExpiresAt).getTime();
    const remainingMs = Math.max(0, expiresAt - reservationNow);
    const totalSeconds = Math.floor(remainingMs / 1000);
    const minutes = Math.floor(totalSeconds / 60);
    const seconds = totalSeconds % 60;
    const paddedSeconds = seconds.toString().padStart(2, "0");
    return `${minutes}:${paddedSeconds}`;
  }, [reservationExpiresAt, reservationNow]);

  const reservationExpired = useMemo(() => {
    if (!reservationExpiresAt) return false;
    const expiresAt = new Date(reservationExpiresAt).getTime();
    return reservationNow >= expiresAt;
  }, [reservationExpiresAt, reservationNow]);

  useEffect(() => {
    let active = true;
    let timer: number | undefined;
    let attempts = 0;

    const handleAddressSelected = (event: Event) => {
      const detail = (event as CustomEvent).detail;
      const selection = Array.isArray(detail) ? detail[0] : detail;
      if (!selection) return;

      const line1 = selection.lahiaadress || selection.paadress || selection.aadress || "";
      const postalCode = selection.sihtnumber || "";
      const city = selection.omavalitsus || selection.asustusyksus || "";
      const region = selection.maakond || "";

      setForm((prev) => ({
        ...prev,
        address: {
          ...prev.address,
          line1,
          city,
          region,
          postalCode,
          country: prev.address.country || "EE",
        },
      }));
      setAddressSelected(true);
    };

    const handleAddressClear = () => {
      setForm((prev) => ({
        ...prev,
        address: {
          ...prev.address,
          line1: "",
          city: "",
          region: "",
          postalCode: "",
          country: prev.address.country || "EE",
        },
      }));
      setAddressSelected(false);
    };

    const init = () => {
      if (!active || inadsInstanceRef.current) return;
      
      const InAadress = window.InAadress;
      const container = document.getElementById("InAadressDiv");
      
      if (!InAadress || !container) {
        if (attempts < 50) {
          attempts += 1;
          timer = window.setTimeout(init, 150);
        }
        return;
      }
      
      try {
        inadsInstanceRef.current = new InAadress({
          container: "InAadressDiv",
          mode: 3,
          ihist: "1993",
          appartment: 0,
          lang: "et",
        });
      } catch (err) {
        console.error("Failed to initialize In-ADS widget:", err);
      }
    };

    document.addEventListener("addressSelected", handleAddressSelected as EventListener);
    document.addEventListener("inadsclear", handleAddressClear as EventListener);
    init();

    return () => {
      active = false;
      if (timer) {
        window.clearTimeout(timer);
      }
      document.removeEventListener("addressSelected", handleAddressSelected as EventListener);
      document.removeEventListener("inadsclear", handleAddressClear as EventListener);
    };
  }, []);

  useEffect(() => {
    let mounted = true;
    async function initStripeElements() {
      if (paymentProvider !== "STRIPE") return;
      const stripe = await stripePromise;
      if (!stripe || !mounted) return;

      stripeRef.current = stripe;
      if (!elementsRef.current) {
        elementsRef.current = stripe.elements();
      }
      const existingCard = elementsRef.current.getElement("card");
      if (existingCard) {
        cardRef.current = existingCard;
        setStripeReady(true);
        return;
      }
      if (!cardRef.current && cardMountRef.current) {
        const card = elementsRef.current.create("card", {
          hidePostalCode: true,
          style: {
            base: {
              color: "#ffffff",
              fontFamily: "Source Sans 3, sans-serif",
              fontSize: "16px",
              "::placeholder": {
                color: "#a3a3a3",
              },
            },
            invalid: {
              color: "#f87171",
            },
          },
        });
        card.on("change", (event: StripeCardElementChangeEvent) => {
          setCardComplete(!!event.complete);
          if (event.error) {
            setError(event.error.message || "Invalid card details");
          }
        });
        card.mount(cardMountRef.current);
        cardRef.current = card;
        setStripeReady(true);
      }
    }

    initStripeElements();
    return () => {
      mounted = false;
      if (cardRef.current) {
        if (typeof cardRef.current.destroy === "function") {
          cardRef.current.destroy();
        } else {
          cardRef.current.unmount();
        }
        cardRef.current = null;
      }
      setStripeReady(false);
    };
  }, [paymentProvider, cart]);

  const subtotal = useMemo(() => {
    if (!cart) return 0;
    return cart.items.reduce((sum, item) => sum + item.unitPrice * item.quantity, 0);
  }, [cart]);

  const shippingCost = useMemo(() => {
    const option = shippingOptions.find((opt) => opt.id === shippingId);
    return option ? option.price : 0;
  }, [shippingOptions, shippingId]);

  const total = subtotal + shippingCost;

  // Validation helper functions
  const validateEmail = (email: string): string | null => {
    if (!email.trim()) return "Email is required";
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    if (!emailRegex.test(email)) return "Please enter a valid email address";
    return null;
  };

  const validatePhone = (phone: string): string | null => {
    if (!phone.trim()) return "Phone number is required";
    if (!/^[\d\s+()-]{7,20}$/.test(phone)) {
      return "Please enter a valid phone number";
      }
    return null;
  };

  const validatePostalCode = (postalCode: string): string | null => {
    if (!postalCode.trim()) return "Postal code is required";
    if (postalCode.length < 3) return "Postal code must be at least 3 characters";
    return null;
  };

  const validateCountry = (country: string): string | null => {
    if (!country.trim()) return "Country code is required";
    if (!/^[A-Z]{2}$/i.test(country)) return "Please enter a valid 2-letter country code";
    return null;
  };

  const requiredErrors = useMemo(() => {
    const errors: Record<string, string> = {};
    if (!form.firstName.trim()) errors.firstName = "First name is required";
    if (!form.lastName.trim()) errors.lastName = "Last name is required";
    
    const emailError = validateEmail(form.email);
    if (emailError) errors.email = emailError;
    
    const phoneError = validatePhone(form.phone);
    if (phoneError) errors.phone = phoneError;

    // Validate individual address fields
    if (!form.address.line1.trim()) errors.addressLine1 = "Street address is required";
    if (!form.address.city.trim()) errors.addressCity = "Town / City is required";
    if (!form.address.region.trim()) errors.addressRegion = "Region / County is required";
    
    const postalCodeError = validatePostalCode(form.address.postalCode);
    if (postalCodeError) errors.addressPostalCode = postalCodeError;
    
    const countryError = validateCountry(form.address.country);
    if (countryError) errors.addressCountry = countryError;

    // Validate shipping option
    if (!shippingId.trim()) errors.shippingId = "Please select a shipping option";

    return errors;
  }, [form, shippingId]);

  const hasRequiredErrors = Object.keys(requiredErrors).length > 0;

  // Helper to mark fields as touched
  const markFieldTouched = (fieldName: string) => {
    setTouchedFields((prev) => new Set(prev).add(fieldName));
  };

  // Helper to check if a field should show its error
  const shouldShowError = (fieldName: string) => {
    return (touchedFields.has(fieldName) || showErrors) && requiredErrors[fieldName];
  };

  const handleCancelCheckout = async () => {
    setIsCancelling(true);
    try {
      await releaseCheckoutReservation(isAuthenticated);
      try {
        await clearCart(isAuthenticated);
      } catch (clearErr) {
        console.warn("Failed to clear cart after checkout cancellation:", clearErr);
      }
      window.dispatchEvent(new Event("cart:updated"));
      navigate("/");
    } catch (err: unknown) {
      console.error("Failed to release reservation:", err);
      try {
        await clearCart(isAuthenticated);
      } catch (clearErr) {
        console.warn("Failed to clear cart after checkout cancellation:", clearErr);
      }
      // Still navigate even if release fails
      window.dispatchEvent(new Event("cart:updated"));
      navigate("/");
    }
  };

  const submitCheckout = async () => {
    if (hasRequiredErrors) {
      setShowErrors(true);
      setError(null);
      return;
    }
    if (!stripeReady) {
      setError("Payment form is still loading. Please wait a moment and try again.");
      return;
    }
    setIsSubmitting(true);
    setError(null);
    setAddressWarning(null);
    try {
      const checkoutData = {
        email: form.email.trim(),
        firstName: form.firstName.trim(),
        lastName: form.lastName.trim(),
        phone: form.phone.trim(),
        shippingAddress: {
          line1: form.address.line1.trim(),
          line2: form.address.line2?.trim() || undefined,
          city: form.address.city.trim(),
          region: form.address.region.trim(),
          postalCode: form.address.postalCode.trim(),
          country: form.address.country.trim(),
        },
        shippingOptionId: shippingId.trim(),
        paymentProvider,
      };
      
      console.log("Sending checkout request:", JSON.stringify(checkoutData, null, 2));
      
      const checkoutResponse: CheckoutResponse = await createCheckout(isAuthenticated, checkoutData);

      const orderId = checkoutResponse.orderId as number;
      const orderNumber = checkoutResponse.orderNumber as string;

      if (!stripeRef.current || !cardRef.current) {
        setError("Stripe is not ready. Check your publishable key.");
        setIsSubmitting(false);
        return;
      }
      if (!cardComplete) {
        setError("Please complete your card details.");
        setIsSubmitting(false);
        return;
      }
      const intent: StripeIntentResponse = await createStripeIntent(orderId);
      const result = await stripeRef.current.confirmCardPayment(intent.clientSecret, {
        payment_method: {
          card: cardRef.current,
          billing_details: {
            name: `${form.firstName} ${form.lastName}`,
            email: form.email,
            phone: form.phone,
            address: {
              line1: form.address.line1,
              line2: form.address.line2,
              city: form.address.city,
              state: form.address.region,
              postal_code: form.address.postalCode,
              country: form.address.country,
            },
          },
        },
      });

      if (result.error) {
        await confirmPayment({
          orderId,
          provider: "STRIPE",
          status: "FAILURE",
          failureReason: result.error.message,
        });
        setError(result.error.message || "Payment failed");
        setIsSubmitting(false);
        return;
      }
      await confirmPayment({ orderId, provider: "STRIPE", status: "SUCCESS" });

      setOrderPlaced(true);

      try {
        await clearCart(isAuthenticated);
      } catch (clearErr) {
        console.warn("Failed to clear cart after successful checkout:", clearErr);
      }

      window.dispatchEvent(new Event("cart:updated"));

      navigate(`/checkout/confirmation?orderId=${orderId}&orderNumber=${orderNumber}&email=${encodeURIComponent(form.email)}`);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : "Checkout failed");
    } finally {
      setIsSubmitting(false);
    }
  };

  if (!cart) {
    return <div className="checkout-container">Loading cart...</div>;
  }

  return (
    <div className="checkout-container">
      <div className="checkout-main">
        <div className="checkout-header">
          <h1>Checkout</h1>
          {reservationTimeLeft && (
            <div className="checkout-timer" aria-live="polite">
              Reserved: {reservationTimeLeft}
            </div>
          )}
        </div>
        <section className="checkout-section">
          <h2>Basic information</h2>
          <div className="checkout-grid">
            <div className="checkout-field">
              <label className="checkout-label">
                First name <span className="required">*</span>
              </label>
              <input
                placeholder="First name"
                value={form.firstName}
                aria-required="true"
                aria-invalid={!!shouldShowError("firstName")}
                className={shouldShowError("firstName") ? "input-error" : ""}
                onChange={(e) => setForm({ ...form, firstName: e.target.value })}
                onBlur={() => markFieldTouched("firstName")}
              />
              {shouldShowError("firstName") && (
                <span className="field-error">{requiredErrors.firstName}</span>
              )}
            </div>
            <div className="checkout-field">
              <label className="checkout-label">
                Last name <span className="required">*</span>
              </label>
              <input
                placeholder="Last name"
                value={form.lastName}
                aria-required="true"
                aria-invalid={!!shouldShowError("lastName")}
                className={shouldShowError("lastName") ? "input-error" : ""}
                onChange={(e) => setForm({ ...form, lastName: e.target.value })}
                onBlur={() => markFieldTouched("lastName")}
              />
              {shouldShowError("lastName") && (
                <span className="field-error">{requiredErrors.lastName}</span>
              )}
            </div>
            <div className="checkout-field">
              <label className="checkout-label">
                Email <span className="required">*</span>
              </label>
              <input
                placeholder="Email"
                type="email"
                value={form.email}
                aria-required="true"
                aria-invalid={!!shouldShowError("email")}
                className={shouldShowError("email") ? "input-error" : ""}
                onChange={(e) => setForm({ ...form, email: e.target.value })}
                onBlur={() => markFieldTouched("email")}
              />
              {shouldShowError("email") && (
                <span className="field-error">{requiredErrors.email}</span>
              )}
            </div>
            <div className="checkout-field">
              <label className="checkout-label">
                Phone <span className="required">*</span>
              </label>
              <input
                placeholder="Phone"
                value={form.phone}
                aria-required="true"
                aria-invalid={!!shouldShowError("phone")}
                className={shouldShowError("phone") ? "input-error" : ""}
                onChange={(e) => setForm({ ...form, phone: e.target.value })}
                onBlur={() => markFieldTouched("phone")}
              />
              {shouldShowError("phone") && (
                <span className="field-error">{requiredErrors.phone}</span>
              )}
            </div>
          </div>
        </section>

        <section className="checkout-section">
          <h2>Shipping address</h2>
          <div id="InAadressDiv" className="inads-container" />
          <div className="checkout-grid address-fields">
            <div className="checkout-field">
              <label className="checkout-label">
                Street address <span className="required">*</span>
              </label>
              <input
                placeholder="Street, house number"
                value={form.address.line1}
                aria-required="true"
                aria-invalid={!!shouldShowError("addressLine1")}
                className={shouldShowError("addressLine1") ? "input-error" : ""}
                onChange={(e) =>
                  setForm({ ...form, address: { ...form.address, line1: e.target.value } })
                }
                onBlur={() => markFieldTouched("addressLine1")}
              />
              {shouldShowError("addressLine1") && (
                <span className="field-error">{requiredErrors.addressLine1}</span>
              )}
            </div>
            <div className="checkout-field">
              <label className="checkout-label">Apartment / unit</label>
              <input
                placeholder="Apt, suite, unit (optional)"
                value={form.address.line2 || ""}
                onChange={(e) =>
                  setForm({ ...form, address: { ...form.address, line2: e.target.value } })
                }
              />
            </div>
            <div className="checkout-field">
              <label className="checkout-label">
                Town / City <span className="required">*</span>
              </label>
              <input
                placeholder="Town / City"
                value={form.address.city}
                aria-required="true"
                aria-invalid={!!shouldShowError("addressCity")}
                className={shouldShowError("addressCity") ? "input-error" : ""}
                onChange={(e) =>
                  setForm({ ...form, address: { ...form.address, city: e.target.value } })
                }
                onBlur={() => markFieldTouched("addressCity")}
              />
              {shouldShowError("addressCity") && (
                <span className="field-error">{requiredErrors.addressCity}</span>
              )}
            </div>
            <div className="checkout-field">
              <label className="checkout-label">
                Region / County <span className="required">*</span>
              </label>
              <input
                placeholder="County / region"
                value={form.address.region}
                aria-required="true"
                aria-invalid={!!shouldShowError("addressRegion")}
                className={shouldShowError("addressRegion") ? "input-error" : ""}
                onChange={(e) =>
                  setForm({ ...form, address: { ...form.address, region: e.target.value } })
                }
                onBlur={() => markFieldTouched("addressRegion")}
              />
              {shouldShowError("addressRegion") && (
                <span className="field-error">{requiredErrors.addressRegion}</span>
              )}
            </div>
            <div className="checkout-field">
              <label className="checkout-label">
                Postal code <span className="required">*</span>
              </label>
              <input
                placeholder="Postal code"
                value={form.address.postalCode}
                aria-required="true"
                aria-invalid={!!shouldShowError("addressPostalCode")}
                className={shouldShowError("addressPostalCode") ? "input-error" : ""}
                onChange={(e) =>
                  setForm({ ...form, address: { ...form.address, postalCode: e.target.value } })
                }
                onBlur={() => markFieldTouched("addressPostalCode")}
              />
              {shouldShowError("addressPostalCode") && (
                <span className="field-error">{requiredErrors.addressPostalCode}</span>
              )}
            </div>
            <div className="checkout-field">
              <label className="checkout-label">
                Country <span className="required">*</span>
              </label>
              <input
                placeholder="Country code (e.g. EE)"
                value={form.address.country}
                aria-required="true"
                aria-invalid={!!shouldShowError("addressCountry")}
                className={shouldShowError("addressCountry") ? "input-error" : ""}
                onChange={(e) =>
                  setForm({ ...form, address: { ...form.address, country: e.target.value } })
                }
                onBlur={() => markFieldTouched("addressCountry")}
              />
              {shouldShowError("addressCountry") && (
                <span className="field-error">{requiredErrors.addressCountry}</span>
              )}
            </div>
          </div>
          {addressWarning && <p className="checkout-warning">{addressWarning}</p>}
        </section>

        <section className="checkout-section">
          <h2>Shipping options</h2>
          <div className="checkout-options">
            {shippingOptions.map((opt) => (
              <label key={opt.id} className="checkout-option">
                <input
                  type="radio"
                  name="shipping"
                  value={opt.id}
                  checked={shippingId === opt.id}
                  onChange={() => setShippingId(opt.id)}
                />
                <span>{opt.name} - {opt.eta}</span>
                <strong>{opt.price.toFixed(2)} {opt.currency}</strong>
              </label>
            ))}
          </div>
          {shouldShowError("shippingId") && (
            <span className="field-error">{requiredErrors.shippingId}</span>
          )}
        </section>

        <section className="checkout-section">
          <h2>Payment</h2>
          <div className="checkout-options">
            <label className="checkout-option">
              <input type="radio" name="payment" value="STRIPE" checked readOnly />
              <span>Credit/Debit (Stripe Sandbox)</span>
            </label>
          </div>

          <div className="checkout-card" ref={cardMountRef} />
          {!stripeReady && <p className="checkout-warning">Loading payment form...</p>}
        </section>

        {reservationExpiresAt && !reservationExpired && (
          <p className="checkout-warning">
            Stock reserved until {new Date(reservationExpiresAt).toLocaleTimeString("en-GB", { hour: "2-digit", minute: "2-digit" })}.
          </p>
        )}
        {reservationExpired && (
          <p className="checkout-error">
            Reservation expired. Please refresh the page to reserve stock again.
          </p>
        )}
        {hasRequiredErrors && showErrors && (
          <p className="checkout-error">
            Please fill in all required fields marked with *.
          </p>
        )}
        {error && <p className="checkout-error">{error}</p>}

        <div className="checkout-actions">
          <button
            className="checkout-cancel"
            onClick={handleCancelCheckout}
            disabled={isCancelling || isSubmitting}
          >
            {isCancelling ? "Cancelling..." : "Cancel Checkout"}
          </button>
          <button
            className="checkout-submit"
            onClick={submitCheckout}
            disabled={isSubmitting || reservationExpired || isLoadingShipping}
          >
            {isSubmitting ? "Processing..." : isLoadingShipping ? "Loading shipping options..." : reservationExpired ? "Reservation expired" : "Place order"}
          </button>
        </div>
      </div>

      <aside className="checkout-summary">
        <h2>Order summary</h2>
        {cart.items.map((item) => (
          <div key={item.id} className="summary-item">
            <div>
              <div className="summary-title">{item.product.name}</div>
              <div className="summary-price">{item.unitPrice.toFixed(2)} EUR</div>
            </div>
            <div className="summary-qty">Qty: {item.quantity}</div>
          </div>
        ))}
        <div className="summary-line">
          <span>Subtotal</span>
          <span>{subtotal.toFixed(2)} EUR</span>
        </div>
        <div className="summary-line">
          <span>Shipping</span>
          <span>{shippingCost.toFixed(2)} EUR</span>
        </div>
        <div className="summary-total">
          <span>Total</span>
          <span>{total.toFixed(2)} EUR</span>
        </div>
      </aside>
    </div>
  );
}

export function Checkout() {
  return <CheckoutContent />;
}
