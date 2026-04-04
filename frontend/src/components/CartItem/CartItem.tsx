import { Link } from "react-router-dom";
import "./CartItem.css";
import type { ImageUrls } from "../../interfaces/ProductInterface";

type CartItemProps = {
  item: {
    id: number;
    product: { 
      id: number; 
      name: string; 
      imageUrl?: string;
      images?: ImageUrls;
    };
    quantity: number;
    unitPrice: number;
  };
  onQuantityChange: (quantity: number) => void;
  onRemove: () => void;
  disabled?: boolean;
};

export function CartItem({ item, onQuantityChange, onRemove, disabled }: CartItemProps) {
  return (
    <div className="cart-item-row">
      <div className="cart-item-media">
        {item.product.imageUrl || item.product.images?.thumbnail ? (
          <img src={item.product.images?.thumbnail || item.product.imageUrl} alt={item.product.name} />
        ) : (
          <div className="cart-item-fallback">No image</div>
        )}
      </div>
      <div className="cart-item-details">
        <Link to={`/products`} className="cart-item-title">
          {item.product.name}
        </Link>
        <div className="cart-item-price">{item.unitPrice.toFixed(2)} EUR</div>
      </div>
      <div className="cart-item-actions">
        <input
          type="number"
          min={1}
          value={item.quantity}
          onChange={(e) => onQuantityChange(parseInt(e.target.value, 10))}
          disabled={disabled}
        />
        <button onClick={onRemove} disabled={disabled}>Remove</button>
      </div>
    </div>
  );
}
