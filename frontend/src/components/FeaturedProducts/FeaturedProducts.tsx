import { useState, useEffect, useCallback } from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { ProductCard } from '../Products/ProductCard';
import { ProductDetailModal } from '../Products/ProductDetailModal';
import type { Product } from '../../interfaces/ProductInterface';
import { searchProducts, fetchCart } from '../../api/api';
import { useAuth } from '../../context/AuthContext';
import './FeaturedProducts.css';

const MAX_ITEMS = 10;

function useVisibleCount() {
    const getCount = () => {
        if (typeof window === 'undefined') return 3;
        if (window.innerWidth <= 480) return 1;
        if (window.innerWidth <= 768) return 2;
        return 3;
    };
    const [count, setCount] = useState(getCount);
    useEffect(() => {
        const handler = () => setCount(getCount());
        window.addEventListener('resize', handler);
        return () => window.removeEventListener('resize', handler);
    }, []);
    return count;
}

export function FeaturedProducts() {
    const [products, setProducts] = useState<Product[]>([]);
    const [currentIndex, setCurrentIndex] = useState(0);
    const [isLoading, setIsLoading] = useState(true);
    const [selectedProduct, setSelectedProduct] = useState<Product | null>(null);
    const [isModalOpen, setIsModalOpen] = useState(false);
    const [cartQuantities, setCartQuantities] = useState<Record<number, number>>({});
    const { isAuthenticated } = useAuth();
    const visibleCount = useVisibleCount();

    // Clamp currentIndex when visibleCount changes on resize
    useEffect(() => {
        setCurrentIndex((i) => {
            const newMax = Math.max(0, products.length - visibleCount);
            return Math.min(i, newMax);
        });
    }, [visibleCount, products.length]);

    useEffect(() => {
        async function loadSaleProducts() {
            setIsLoading(true);
            try {
                // Fetch a large page of products to find ones on sale
                const result = await searchProducts({ page: 0, size: 100 });
                const onSale = result.content
                    .filter((p: Product) => p.salePrice && p.salePrice < p.price)
                    .map((p: Product) => ({
                        ...p,
                        _discountPercent: Math.round(((p.price - p.salePrice!) / p.price) * 100),
                    }))
                    .sort((a: any, b: any) => b._discountPercent - a._discountPercent)
                    .slice(0, MAX_ITEMS);
                setProducts(onSale);
            } catch (err) {
                console.error('Failed to load featured products:', err);
            } finally {
                setIsLoading(false);
            }
        }
        loadSaleProducts();
    }, []);

    const refreshCartQuantities = useCallback(async () => {
        try {
            const cart = await fetchCart(isAuthenticated);
            const quantities: Record<number, number> = {};
            for (const item of cart.items) {
                quantities[item.product.id] = item.quantity;
            }
            setCartQuantities(quantities);
        } catch {
            // ignore
        }
    }, [isAuthenticated]);

    useEffect(() => {
        refreshCartQuantities();
        const handler = () => refreshCartQuantities();
        window.addEventListener('cart:updated', handler);
        return () => window.removeEventListener('cart:updated', handler);
    }, [refreshCartQuantities]);

    const maxIndex = Math.max(0, products.length - visibleCount);
    const canGoLeft = currentIndex > 0;
    const canGoRight = currentIndex < maxIndex;

    const goLeft = () => {
        if (canGoLeft) setCurrentIndex((i) => i - 1);
    };

    const goRight = () => {
        if (canGoRight) setCurrentIndex((i) => i + 1);
    };

    const handleProductClick = (product: Product) => {
        setSelectedProduct(product);
        setIsModalOpen(true);
    };

    const handleModalClose = () => {
        setIsModalOpen(false);
        setSelectedProduct(null);
    };

    const handleProductUpdate = (updatedProduct: Product) => {
        setSelectedProduct(updatedProduct);
        setProducts((prev) =>
            prev.map((p) => (p.id === updatedProduct.id ? updatedProduct : p))
        );
    };

    const handleModalProductNavigate = (product: Product) => {
        setSelectedProduct(product);
        setIsModalOpen(true);
    };

    if (isLoading) {
        return (
            <section className="featured-products">
                <h2 className="featured-products__title">On Sale</h2>
                <div className="featured-products__loading">Loading deals...</div>
            </section>
        );
    }

    if (products.length === 0) return null;

    return (
        <section className="featured-products">
            <h2 className="featured-products__title">On Sale</h2>

            <div className="featured-products__carousel">
                <button
                    className="featured-products__arrow featured-products__arrow--left"
                    onClick={goLeft}
                    disabled={!canGoLeft}
                    aria-label="Previous product"
                >
                    <ChevronLeft size={28} />
                </button>

                <div className="featured-products__track-wrapper">
                    <div
                        className="featured-products__track"
                        style={{
                            transform: `translateX(-${currentIndex * (100 / visibleCount)}%)`,
                        }}
                    >
                        {products.map((product) => (
                            <div className="featured-products__slide" key={product.id}>
                                <ProductCard
                                    product={product}
                                    currentCartQuantity={cartQuantities[product.id] ?? 0}
                                    onProductClick={handleProductClick}
                                />
                            </div>
                        ))}
                    </div>
                </div>

                <button
                    className="featured-products__arrow featured-products__arrow--right"
                    onClick={goRight}
                    disabled={!canGoRight}
                    aria-label="Next product"
                >
                    <ChevronRight size={28} />
                </button>
            </div>

            {/* Dot indicators */}
            <div className="featured-products__dots">
                {Array.from({ length: maxIndex + 1 }).map((_, i) => (
                    <button
                        key={i}
                        className={`featured-products__dot ${i === currentIndex ? 'featured-products__dot--active' : ''}`}
                        onClick={() => setCurrentIndex(i)}
                        aria-label={`Go to slide ${i + 1}`}
                    />
                ))}
            </div>

            <ProductDetailModal
                product={selectedProduct}
                isOpen={isModalOpen}
                onClose={handleModalClose}
                onProductUpdate={handleProductUpdate}
                onProductNavigate={handleModalProductNavigate}
                currentCartQuantity={selectedProduct ? (cartQuantities[selectedProduct.id] ?? 0) : 0}
            />
        </section>
    );
}
