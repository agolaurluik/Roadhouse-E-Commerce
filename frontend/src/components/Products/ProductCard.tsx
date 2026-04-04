
import { ShoppingCart, AlertCircle } from 'lucide-react';
import { useState } from 'react';
import { ImageWithFallback } from '../../ImageWithFallback';
import type { Product } from '../../interfaces/ProductInterface';
import { addCartItem } from '../../api/api';
import { useAuth } from '../../context/AuthContext';
import './ProductCard.css';

interface ProductCardProps {
  product: Product;
  currentCartQuantity?: number;
  onProductClick?: (product: Product) => void;
}

export function ProductCard({ product, currentCartQuantity = 0, onProductClick }: ProductCardProps) {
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
      className="product-card"
      onClick={() => onProductClick?.(product)}
      style={{ cursor: 'pointer' }}
    >
      <div className="product-image-container">
        <ImageWithFallback
          src={product.images?.thumbnail || product.imageUrl || `https://images.unsplash.com/photo-1511379938547-c1f69419868d?w=600&q=80`}
          alt={product.name}
          className="product-image"
        />
        {product.salePrice && (
          <div className="product-sale-badge">
            {discountPercent}% OFF
          </div>
        )}
      </div>
      
      <div className="product-info">
        <div>
          <h3 className="product-name">{product.name}</h3>
          <p className="product-description">{product.description}</p>
          <div className="product-rating">
            <span className="product-rating-stars">
              {'★'.repeat(Math.round(productRating))}
              {'☆'.repeat(5 - Math.round(productRating))}
            </span>
            <span className="product-rating-value">({productRating.toFixed(1)})</span>
          </div>
        </div>
        
        <div className="product-footer">
          <div className="product-price-section">
            {product.salePrice ? (
              <>
                <p className="product-price-original">${product.price.toFixed(2)}</p>
                <p className="product-price-sale">${product.salePrice.toFixed(2)}</p>
              </>
            ) : (
              <p className="product-price">${product.price.toFixed(2)}</p>
            )}
          </div>
          <div style={{ display: 'flex', flexDirection: 'column', width: '100%', gap: '0.5rem' }}>
            {error && (
              <div className="product-error-message">
                <AlertCircle size={16} />
                <span>{error}</span>
              </div>
            )}
            <button 
              className="btn-add-to-cart"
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
    </div>
  );
}