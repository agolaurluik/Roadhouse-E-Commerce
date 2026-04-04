import { useState, useEffect, useCallback, useRef } from 'react';
import './Products.css';
import { ProductCard } from './ProductCard';
import { ProductListCard } from './ProductListCard.tsx';
import { ProductDetailModal } from './ProductDetailModal';
import type { Product } from '../../interfaces/ProductInterface';
import { fetchCart, searchProducts } from '../../api/api';
import { useAuth } from '../../context/AuthContext';

type ProductViewMode = 'grid' | 'list';

interface ProductsProps {
  selectedCategories?: number[];
  selectedBrands?: number[];
  priceRange?: [number, number];
    sortBy?: string;
    searchName?: string;
    viewMode?: ProductViewMode;
  pageSize?: number;
  enableInfiniteScroll?: boolean;
  showEndMessage?: boolean;
    currentPage?: number;
    onPageChange?: (page: number) => void;
  onProductClick?: (productId: number) => void;
  onModalClose?: () => void;
  onProductCountChange?: (count: number) => void;
  searchParams?: URLSearchParams;
}

const EMPTY_IDS: number[] = [];
const DEFAULT_PRICE_RANGE: [number, number] = [0, 3000];
const PAGE_WINDOW = 5;

export function Products({
    selectedCategories,
    selectedBrands,
    priceRange,
    sortBy = 'default',
    searchName = '',
    viewMode = 'grid',
    pageSize = 25,
    enableInfiniteScroll = false,
    showEndMessage = true,
    currentPage,
    onPageChange,
    onProductClick,
    onModalClose,
    onProductCountChange,
    searchParams,
}: ProductsProps) {
    const resolvedCategories = selectedCategories ?? EMPTY_IDS;
    const resolvedBrands = selectedBrands ?? EMPTY_IDS;
    const resolvedPriceRange = priceRange ?? DEFAULT_PRICE_RANGE;
    const [products, setProducts] = useState<Product[]>([]);
    const [isLoading, setIsLoading] = useState(false);
    const [hasMore, setHasMore] = useState(true);
    const [totalPages, setTotalPages] = useState(0);
    const [selectedProduct, setSelectedProduct] = useState<Product | null>(null);
    const [isModalOpen, setIsModalOpen] = useState(false);
    const [cartQuantities, setCartQuantities] = useState<Record<number, number>>({});
    const [internalPage, setInternalPage] = useState(1);
    const observerTarget = useRef<HTMLDivElement>(null);
    const loadingRef = useRef(false);
    const pageRef = useRef(0);
    const productsAreaTopRef = useRef<HTMLDivElement>(null);
    const { isAuthenticated } = useAuth();
    const isListView = viewMode === 'list';
    const effectiveCurrentPage = Math.max(1, currentPage ?? internalPage);

    // Initialize modal from URL
    useEffect(() => {
        const productIdParam = searchParams?.get('productId');
        if (productIdParam && products.length > 0) {
            const productId = Number(productIdParam);
            const product = products.find((p) => p.id === productId);
            if (product) {
                setSelectedProduct(product);
                setIsModalOpen(true);
            }
        }
    }, [searchParams, products]);

    // Handle product card click
    const handleProductCardClick = (product: Product) => {
        setSelectedProduct(product);
        setIsModalOpen(true);
        onProductClick?.(product.id);
    };

    // Handle modal close
    const handleModalClose = () => {
        setIsModalOpen(false);
        setSelectedProduct(null);
        onModalClose?.();
    };

    // Handle product update from modal (e.g., after review submission)
    const handleProductUpdate = (updatedProduct: Product) => {
        setSelectedProduct(updatedProduct);
        setProducts((prevProducts) =>
            prevProducts.map((p) => (p.id === updatedProduct.id ? updatedProduct : p)),
        );
    };

    const handleModalProductNavigate = (product: Product) => {
        setSelectedProduct(product);
        setIsModalOpen(true);
        onProductClick?.(product.id);
    };

    const loadProducts = useCallback(
        async (pageNum: number) => {
            if (loadingRef.current) return;

            loadingRef.current = true;
            setIsLoading(true);
            try {
                const result = await searchProducts({
                    page: pageNum,
                    size: pageSize,
                    categoryIds: resolvedCategories.length > 0 ? resolvedCategories : undefined,
                    brandIds: resolvedBrands.length > 0 ? resolvedBrands : undefined,
                    minPrice: resolvedPriceRange[0],
                    maxPrice: resolvedPriceRange[1],
                    name: searchName || undefined,
                    sortBy: sortBy !== 'default' ? sortBy : undefined,
                });

                const totalPages = Number.isFinite(result.totalPages) ? result.totalPages : 0;
                const totalElements = Number.isFinite(result.totalElements)
                    ? result.totalElements
                    : result.content.length;

                setTotalPages(totalPages);
                onProductCountChange?.(totalElements);

                if (!enableInfiniteScroll && totalPages > 0 && pageNum > totalPages - 1) {
                    const fallbackPage = totalPages;
                    if (onPageChange) {
                        onPageChange(fallbackPage);
                    } else {
                        setInternalPage(fallbackPage);
                    }
                    return;
                }

                if (enableInfiniteScroll && pageNum > 0) {
                    setProducts((prev) => [...prev, ...result.content]);
                } else {
                    setProducts(result.content);
                }

                setHasMore(enableInfiniteScroll && pageNum < totalPages - 1);
            } catch (error) {
                console.error('Failed to load products:', error);
            } finally {
                loadingRef.current = false;
                setIsLoading(false);
            }
        },
        [
            enableInfiniteScroll,
            onPageChange,
            onProductCountChange,
            pageSize,
            resolvedBrands,
            resolvedCategories,
            resolvedPriceRange,
            searchName,
            sortBy,
        ],
    );

    const refreshCartQuantities = useCallback(async () => {
        try {
            const cart = await fetchCart(isAuthenticated);
            const quantities: Record<number, number> = {};
            for (const item of cart.items) {
                quantities[item.product.id] = item.quantity;
            }
            setCartQuantities(quantities);
        } catch (error) {
            console.error('Failed to fetch cart quantities:', error);
        }
    }, [isAuthenticated]);

    // Product loading: infinite mode appends, pagination mode loads selected page only.
    useEffect(() => {
        if (enableInfiniteScroll) {
            setProducts([]);
            pageRef.current = 0;
            setHasMore(true);
            loadProducts(0);
            return;
        }

        loadProducts(effectiveCurrentPage - 1);
    }, [enableInfiniteScroll, loadProducts, effectiveCurrentPage]);

    // Infinite scroll observer
    useEffect(() => {
        if (!enableInfiniteScroll) return;
        const observer = new IntersectionObserver(
            (entries) => {
                if (entries[0].isIntersecting && hasMore && !loadingRef.current) {
                    const nextPage = pageRef.current + 1;
                    pageRef.current = nextPage;
                    loadProducts(nextPage);
                }
            },
            { threshold: 0.1 },
        );

        if (observerTarget.current) {
            observer.observe(observerTarget.current);
        }

        return () => {
            if (observerTarget.current) {
                observer.unobserve(observerTarget.current);
            }
        };
    }, [enableInfiniteScroll, hasMore, loadProducts]);

    useEffect(() => {
        refreshCartQuantities();
        const handleCartUpdate = () => {
            refreshCartQuantities();
        };
        window.addEventListener('cart:updated', handleCartUpdate);
        return () => {
            window.removeEventListener('cart:updated', handleCartUpdate);
        };
    }, [refreshCartQuantities]);

    const goToPage = (requestedPage: number) => {
        const maxPage = Math.max(1, totalPages);
        const nextPage = Math.max(1, Math.min(maxPage, requestedPage));
        if (nextPage === effectiveCurrentPage) return;

        if (onPageChange) {
            onPageChange(nextPage);
        } else {
            setInternalPage(nextPage);
        }

        productsAreaTopRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    };

    const getPageIndicators = (): Array<number | 'ellipsis'> => {
        if (totalPages <= 0) return [];
        if (totalPages <= PAGE_WINDOW + 2) {
            return Array.from({ length: totalPages }, (_, index) => index + 1);
        }

        const indicators: Array<number | 'ellipsis'> = [1];
        const halfWindow = Math.floor(PAGE_WINDOW / 2);
        const start = Math.max(2, effectiveCurrentPage - halfWindow);
        const end = Math.min(totalPages - 1, effectiveCurrentPage + halfWindow);

        if (start > 2) {
            indicators.push('ellipsis');
        }

        for (let page = start; page <= end; page++) {
            indicators.push(page);
        }

        if (end < totalPages - 1) {
            indicators.push('ellipsis');
        }

        indicators.push(totalPages);
        return indicators;
    };

    const renderPaginationControls = (position: 'top' | 'bottom') => {
        if (enableInfiniteScroll || totalPages <= 0) {
            return null;
        }

        const indicators = getPageIndicators();

        return (
            <div className={`products-pagination products-pagination-${position}`}>
                <button
                    type="button"
                    className="products-page-nav products-page-prev"
                    onClick={() => goToPage(effectiveCurrentPage - 1)}
                    disabled={effectiveCurrentPage <= 1 || isLoading}
                >
                    Previous
                </button>

                <div className="products-page-numbers" aria-label={`Products pages (${position})`}>
                    {indicators.map((indicator, index) => {
                        if (indicator === 'ellipsis') {
                            return (
                                <span key={`ellipsis-${position}-${index}`} className="products-page-ellipsis" aria-hidden="true">
                                    ...
                                </span>
                            );
                        }

                        return (
                            <button
                                key={`${position}-page-${indicator}`}
                                type="button"
                                className={`products-page-number ${indicator === effectiveCurrentPage ? 'active' : ''}`}
                                onClick={() => goToPage(indicator)}
                                aria-current={indicator === effectiveCurrentPage ? 'page' : undefined}
                                disabled={isLoading}
                            >
                                {indicator}
                            </button>
                        );
                    })}
                </div>

                <button
                    type="button"
                    className="products-page-nav products-page-next"
                    onClick={() => goToPage(effectiveCurrentPage + 1)}
                    disabled={effectiveCurrentPage >= totalPages || isLoading}
                >
                    Next
                </button>
            </div>
        );
    };

    return (
        <div className="products-wrapper">
            <div ref={productsAreaTopRef} />
            {renderPaginationControls('top')}

            <div className={`products-container ${isListView ? 'list-view' : ''}`.trim()}>
                {products.map((product) =>
                    isListView ? (
                        <ProductListCard
                            key={product.id}
                            product={product}
                            currentCartQuantity={cartQuantities[product.id] ?? 0}
                            onProductClick={handleProductCardClick}
                        />
                    ) : (
                        <ProductCard
                            key={product.id}
                            product={product}
                            currentCartQuantity={cartQuantities[product.id] ?? 0}
                            onProductClick={handleProductCardClick}
                        />
                    ),
                )}

                {enableInfiniteScroll && <div ref={observerTarget} className="products-observer" />}

                {isLoading && (
                    <div className="products-loading">
                        <p>{enableInfiniteScroll ? 'Loading more products...' : 'Loading products...'}</p>
                    </div>
                )}

                {showEndMessage && enableInfiniteScroll && !hasMore && products.length > 0 && (
                    <div className="products-end">
                        <p>No more products</p>
                    </div>
                )}
            </div>

            {renderPaginationControls('bottom')}

            <ProductDetailModal
                product={selectedProduct}
                isOpen={isModalOpen}
                onClose={handleModalClose}
                onProductUpdate={handleProductUpdate}
                onProductNavigate={handleModalProductNavigate}
                currentCartQuantity={selectedProduct ? (cartQuantities[selectedProduct.id] ?? 0) : 0}
            />
        </div>
    );
}