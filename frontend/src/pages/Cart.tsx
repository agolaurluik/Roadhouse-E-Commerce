import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { AlertCircle } from "lucide-react";
import { useAuth } from "../context/AuthContext";
import { clearCart, fetchCart, removeCartItem, updateCartItem } from "../api/api";
import { CartItem as CartItemRow } from "../components/CartItem/CartItem";
import "./Cart.css";

type CartItem = {
  id: number;
  product: { id: number; name: string; imageUrl?: string };
  quantity: number;
  unitPrice: number;
};

type Cart = {
  id: number;
  items: CartItem[];
};

const getErrorMessage = (errorMessage: string): string => {
  const match = errorMessage.match(/Insufficient stock for (.*): available (\d+), requested (\d+)/i);
  if (match) {
    const [, name, available] = match;
    return `Only ${available} left in stock for ${name}.`;
  }
  if (errorMessage.includes('400')) {
    return 'Some items in your cart exceed available stock. Please adjust the quantities.';
  }
  return errorMessage;
};

export function CartPage() {
  const { isAuthenticated } = useAuth();
  const [cart, setCart] = useState<Cart | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [isBusy, setIsBusy] = useState(false);

  useEffect(() => {
    fetchCart(isAuthenticated)
      .then(setCart)
      .catch((err) => setError(err.message));
  }, [isAuthenticated]);

  const subtotal = useMemo(() => {
    if (!cart) return 0;
    return cart.items.reduce((sum, item) => sum + item.unitPrice * item.quantity, 0);
  }, [cart]);

  const updateQuantity = async (item: CartItem, quantity: number) => {
    if (quantity <= 0) return;
    setIsBusy(true);
    setError(null);
    try {
      const updated = await updateCartItem(isAuthenticated, {
        productId: item.product.id,
        quantity,
      });
      setCart(updated);
      setError(null);
      window.dispatchEvent(new Event('cart:updated'));
    } catch (err: any) {
      const friendlyError = getErrorMessage(err.message);
      setError(friendlyError);
    } finally {
      setIsBusy(false);
    }
  };

  const removeItem = async (item: CartItem) => {
    setIsBusy(true);
    setError(null);
    try {
      const updated = await removeCartItem(isAuthenticated, item.product.id);
      setCart(updated);
      setError(null);
      window.dispatchEvent(new Event('cart:updated'));
    } catch (err: any) {
      setError(getErrorMessage(err.message));
    } finally {
      setIsBusy(false);
    }
  };

  const clearAll = async () => {
    setIsBusy(true);
    setError(null);
    try {
      await clearCart(isAuthenticated);
      setCart({ id: cart?.id ?? 0, items: [] });
      setError(null);
      window.dispatchEvent(new Event('cart:updated'));
    } catch (err: any) {
      setError(getErrorMessage(err.message));
    } finally {
      setIsBusy(false);
    }
  };

  if (!cart) {
    return <div className="cart-page">Loading cart...</div>;
  }

  return (
    <div className="cart-page">
      <div className="cart-header">
        <h1>Your cart</h1>
        <button className="cart-clear" onClick={clearAll} disabled={isBusy || cart.items.length === 0}>
          Clear cart
        </button>
      </div>

      {error && (
        <div className="cart-error-container">
          <AlertCircle size={20} />
          <div className="cart-error-content">
            <p className="cart-error">{error}</p>
            <button className="cart-error-close" onClick={() => setError(null)}>
              Dismiss
            </button>
          </div>
        </div>
      )}

      <div className="cart-grid">
        <section className="cart-items">
          {cart.items.length === 0 ? (
            <div className="cart-empty">
              <p>Your cart is empty.</p>
              <Link to="/products" className="cart-link">Continue shopping</Link>
            </div>
          ) : (
            cart.items.map((item) => (
              <CartItemRow
                key={item.id}
                item={item}
                onQuantityChange={(qty) => updateQuantity(item, qty)}
                onRemove={() => removeItem(item)}
                disabled={isBusy}
              />
            ))
          )}
        </section>

        <aside className="cart-summary">
          <h2>Summary</h2>
          <div className="cart-line">
            <span>Subtotal</span>
            <span>{subtotal.toFixed(2)} EUR</span>
          </div>
          <p className="cart-note">Shipping calculated at checkout.</p>
          <Link to="/checkout" className="cart-checkout" aria-disabled={cart.items.length === 0}>
            Go to checkout
          </Link>
        </aside>
      </div>
    </div>
  );
}
