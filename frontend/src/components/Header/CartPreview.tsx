import { useState, useEffect } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { ShoppingCart } from 'lucide-react';
import { fetchCart, removeCartItem } from '../../api/api';
import type { CartItemResponse } from '../../api/api';
import './CartPreview.css';

interface CartPreviewProps {
  cartCount: number;
  isAuthenticated: boolean;
}

export function CartPreview({ cartCount, isAuthenticated }: CartPreviewProps) {
  const [showPreview, setShowPreview] = useState(false);
  const [recentItems, setRecentItems] = useState<CartItemResponse[]>([]);
  const [isLoading, setIsLoading] = useState(false);
  const location = useLocation();

  // Disable dropdown on cart and checkout pages
  const isDropdownDisabled = location.pathname.includes('/cart') || location.pathname.includes('/checkout');

  const loadRecentItems = async () => {
    if (!showPreview || !cartCount) return;
    
    setIsLoading(true);
    try {
      const cart = await fetchCart(isAuthenticated);
      // Get the last 3 items
      const lastThreeItems = cart.items.slice(-3).reverse();
      setRecentItems(lastThreeItems);
    } catch (error) {
      console.error('Failed to load cart items:', error);
      setRecentItems([]);
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    if (showPreview) {
      void loadRecentItems();
    }
  }, [showPreview]);

  // Close dropdown when navigating to cart or checkout page
  useEffect(() => {
    if (isDropdownDisabled) {
      setShowPreview(false);
    }
  }, [isDropdownDisabled]);

  // Reload items when cart is updated
  useEffect(() => {
    if (showPreview) {
      const handleCartUpdated = () => {
        void loadRecentItems();
      };
      
      window.addEventListener('cart:updated', handleCartUpdated);
      return () => window.removeEventListener('cart:updated', handleCartUpdated);
    }
  }, [showPreview, isAuthenticated]);

  const handleRemoveItem = async (e: React.MouseEvent, productId: number) => {
    e.preventDefault();
    e.stopPropagation();
    
    try {
      await removeCartItem(isAuthenticated, productId);
      window.dispatchEvent(new Event('cart:updated'));
      await loadRecentItems();
    } catch (error) {
      console.error('Failed to remove item from cart:', error);
    }
  };

  return (
    <div
      className="cart-preview-container"
      onMouseEnter={() => !isDropdownDisabled && cartCount > 0 && setShowPreview(true)}
      onMouseLeave={() => setShowPreview(false)}
    >
      <Link className="cart-nav" to={'/cart'}>
        <ShoppingCart />
        <span>Cart</span>
        {cartCount > 0 && <span className="cart-badge">{cartCount}</span>}
      </Link>

      {/* Cart Preview Dropdown */}
      {!isDropdownDisabled && showPreview && cartCount > 0 && (
        <div className="cart-preview-dropdown">
          {isLoading ? (
            <div className="cart-preview-item loading">
              <span>Loading...</span>
            </div>
          ) : recentItems.length > 0 ? (
            <>
              {recentItems.map((item) => (
                <div key={item.id} className="cart-preview-item">
                  <img
                    src={item.product.imageUrl}
                    alt={item.product.name}
                    className="cart-preview-image"
                    onError={(e) => {
                      (e.target as HTMLImageElement).style.display = 'none';
                    }}
                  />
                  <div className="cart-preview-content">
                    <div className="cart-preview-name">{item.product.name}</div>
                    <div className="cart-preview-details">
                      <span className="cart-preview-quantity">Qty: {item.quantity}</span>
                      <span className="cart-preview-price">${(item.unitPrice * item.quantity).toFixed(2)}</span>
                    </div>
                  </div>
                  <button
                    className="cart-preview-remove"
                    onClick={(e) => handleRemoveItem(e, item.product.id)}
                    aria-label="Remove from cart"
                    title="Remove from cart"
                  >
                    ×
                  </button>
                </div>
              ))}
              <Link to="/cart" className="cart-preview-item view-cart">
                <span>View Cart ({cartCount} items)</span>
              </Link>
            </>
          ) : (
            <div className="cart-preview-item empty">
              <span>Your cart is empty</span>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
