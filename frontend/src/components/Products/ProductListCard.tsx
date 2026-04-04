import { ShoppingCart, AlertCircle } from 'lucide-react';
import { useState } from 'react';
import { ImageWithFallback } from '../../ImageWithFallback';
import type { Product } from '../../interfaces/ProductInterface';
import { addCartItem } from '../../api/api';
import { useAuth } from '../../context/AuthContext';
import './ProductListCard.css';

interface ProductListCardProps {
  product: Product;
  currentCartQuantity?: number;
  onProductClick?: (product: Product) => void;
}

export function ProductListCard({
  product,
  currentCartQuantity = 0,
  onProductClick,
}: ProductListCardProps) {
  const { isAuthenticated } = useAuth();
  const [isAdding, setIsAdding] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const discountPercent = product.salePrice
    ? Math.round(((product.price - product.salePrice) / product.price) * 100)
    : 0;

  const productRating = product.averageRating ?? product.rating ?? 0;
  const isOutOfStock = product.stockQuantity <= 0;
  const remainingStock = Math.max(0, product.stockQuantity - currentCartQuantity);
  const hasReachedLimit = remainingStock <= 0;

  const formatStockMessage = (message: string) => {
    const match = message.match(/Insufficient stock for (.*): available (\d+), requested (\d+)/i);
    if (!match) return message;
    const [, name, available] = match;
    return `Only ${available} left in stock for ${name}.`;
  };

  return (
    <div
      className="product-list-card"
      onClick={() => onProductClick?.(product)}
      style={{ cursor: 'pointer' }}
    >
      <div className="product-list-image-container">
        <ImageWithFallback
          src={product.images?.medium || product.images?.thumbnail || product.imageUrl || `https://images.unsplash.com/photo-1511379938547-c1f69419868d?w=800&q=80`}
          alt={product.name}
          className="product-list-image"
        />
        {product.salePrice && (
          <div className="product-list-sale-badge">
            {discountPercent}% OFF
          </div>
        )}
      </div>

      <div className="product-list-content">
        <div className="product-list-main">
          <h3 className="product-list-name">{product.name}</h3>
          <p className="product-list-description">{product.description}</p>
          <div className="product-list-rating">
            <span className="product-list-rating-stars">
              {'★'.repeat(Math.round(productRating))}
              {'☆'.repeat(5 - Math.round(productRating))}
            </span>
            <span className="product-list-rating-value">({productRating.toFixed(1)})</span>
          </div>
        </div>

        <div className="product-list-actions">
          <div className="product-list-price-section">
            {product.salePrice ? (
              <>
                <p className="product-list-price-original">${product.price.toFixed(2)}</p>
                <p className="product-list-price-sale">${product.salePrice.toFixed(2)}</p>
              </>
            ) : (
              <p className="product-list-price">${product.price.toFixed(2)}</p>
            )}
          </div>

          {error && (
            <div className="product-list-error-message">
              <AlertCircle size={16} />
              <span>{error}</span>
            </div>
          )}

          <button
            className="product-list-add-to-cart"
            onClick={async (e) => {
              e.stopPropagation();
              if (isAdding || isOutOfStock || hasReachedLimit) {
                if (isOutOfStock) {
                  setError('Out of stock.');
                } else if (hasReachedLimit) {
                  setError('You already have the maximum available quantity in your cart.');
                }
                return;
              }
              try {
                setError(null);
                setIsAdding(true);
                await addCartItem(isAuthenticated, { productId: product.id, quantity: 1 });
                setError(null);
                window.dispatchEvent(new Event('cart:updated'));
              } catch (err: any) {
                const message = err.message || 'Failed to add item to cart';
                setError(formatStockMessage(message));
                console.error('Failed to add item to cart:', err);
              } finally {
                setIsAdding(false);
              }
            }}
            disabled={isAdding || isOutOfStock || hasReachedLimit}
          >
            <ShoppingCart size={18} />
            {isOutOfStock ? 'Out of Stock' : hasReachedLimit ? 'Limit Reached' : isAdding ? 'Adding...' : 'Add to Cart'}
          </button>
        </div>
      </div>
    </div>
  );
}
