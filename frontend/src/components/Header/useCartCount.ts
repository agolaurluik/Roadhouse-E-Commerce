import { useEffect, useState } from 'react';
import { fetchCart } from '../../api/api';

export function useCartCount(isAuthenticated: boolean) {
  const [cartCount, setCartCount] = useState(0);

  useEffect(() => {
    let mounted = true;

    const loadCartCount = () => {
      fetchCart(isAuthenticated)
        .then((cart) => {
          if (!mounted) return;
          const count = cart.items.reduce((sum, item) => sum + item.quantity, 0);
          setCartCount(count);
        })
        .catch(() => {
          if (mounted) setCartCount(0);
        });
    };

    loadCartCount();

    const handleCartUpdated = () => {
      loadCartCount();
    };

    window.addEventListener('cart:updated', handleCartUpdated);
    return () => {
      mounted = false;
      window.removeEventListener('cart:updated', handleCartUpdated);
    };
  }, [isAuthenticated]);

  return cartCount;
}
