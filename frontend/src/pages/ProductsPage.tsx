
import { useState, useEffect } from "react";
import { useSearchParams } from "react-router-dom";
import { FilterSidebar } from "../components/FilterSidebar/FilterSidebar";
import { ProductSorting } from "../components/Products/ProductSorting";
import { Products as ProductsGrid } from "../components/Products/Products";
import "./ProductsPage.css";

const DEFAULT_PRICE_RANGE: [number, number] = [0, 5000];

const parsePageParam = (value: string | null): number => {
    const parsed = Number(value);
    if (!Number.isFinite(parsed) || parsed < 1) {
        return 1;
    }
    return Math.floor(parsed);
};

export function ProductsPage() {
    const [searchParams, setSearchParams] = useSearchParams();
    const [selectedCategories, setSelectedCategories] = useState<number[]>([]);
    const [selectedBrands, setSelectedBrands] = useState<number[]>([]);
    const [priceRange, setPriceRange] = useState<[number, number]>(DEFAULT_PRICE_RANGE);
    const [sortBy, setSortBy] = useState<string>(searchParams.get('sortBy') || 'default');
    const [searchName, setSearchName] = useState<string>(searchParams.get('search') || '');
    const [viewMode, setViewMode] = useState<'grid' | 'list'>(searchParams.get('view') === 'list' ? 'list' : 'grid');
    const [currentPage, setCurrentPage] = useState<number>(parsePageParam(searchParams.get('page')));
    const [productCount, setProductCount] = useState(0);
    const [isCompactLayout, setIsCompactLayout] = useState(false);
    const [isFilterDrawerOpen, setIsFilterDrawerOpen] = useState(false);

    useEffect(() => {
        if (typeof window === 'undefined') {
            return;
        }

        const media = window.matchMedia('(max-width: 900px)');
        const updateLayout = () => {
            const compact = media.matches;
            setIsCompactLayout(compact);
            if (!compact) {
                setIsFilterDrawerOpen(false);
            }
        };

        updateLayout();
        media.addEventListener('change', updateLayout);

        return () => media.removeEventListener('change', updateLayout);
    }, []);

    useEffect(() => {
        if (typeof document === 'undefined') {
            return;
        }

        const previousOverflow = document.body.style.overflow;
        if (isFilterDrawerOpen) {
            document.body.style.overflow = 'hidden';
        }

        return () => {
            document.body.style.overflow = previousOverflow;
        };
    }, [isFilterDrawerOpen]);

    // Initialize state from URL parameters
    useEffect(() => {
        const categoriesParam = searchParams.get('categories');
        const brandsParam = searchParams.get('brands');
        const minPriceParam = searchParams.get('minPrice');
        const maxPriceParam = searchParams.get('maxPrice');
        const sortParam = searchParams.get('sortBy');
        const searchParam = searchParams.get('search');
        const viewParam = searchParams.get('view');
        const pageParam = searchParams.get('page');

        setSelectedCategories(categoriesParam ? categoriesParam.split(',').map(Number) : []);
        setSelectedBrands(brandsParam ? brandsParam.split(',').map(Number) : []);

        if (minPriceParam && maxPriceParam) {
            setPriceRange([Number(minPriceParam), Number(maxPriceParam)]);
        } else {
            setPriceRange(DEFAULT_PRICE_RANGE);
        }

        setSortBy(sortParam || 'default');
        setSearchName(searchParam || '');
        setViewMode(viewParam === 'list' ? 'list' : 'grid');
        setCurrentPage(parsePageParam(pageParam));
    }, [searchParams]);

    // Update URL when filters change
    const handleSetCategories = (categories: number[]) => {
        setSelectedCategories(categories);
        updateUrlParams({ categories: categories.length > 0 ? categories : null, page: 1 });
    };

    const handleSetBrands = (brands: number[]) => {
        setSelectedBrands(brands);
        updateUrlParams({ brands: brands.length > 0 ? brands : null, page: 1 });
    };

    const handleSetPriceRange = (range: [number, number]) => {
        setPriceRange(range);
        updateUrlParams({ priceRange: range, page: 1 });
    };

    const updateUrlParams = (params: {
        categories?: number[] | null;
        brands?: number[] | null;
        priceRange?: [number, number];
        productId?: number | null;
        sortBy?: string;
        search?: string;
        view?: 'grid' | 'list';
        page?: number | null;
    }) => {
        const newParams = new URLSearchParams(searchParams);
        
        if (params.categories !== undefined) {
            if (params.categories && params.categories.length > 0) {
                newParams.set('categories', params.categories.join(','));
            } else {
                newParams.delete('categories');
            }
        }
        
        if (params.brands !== undefined) {
            if (params.brands && params.brands.length > 0) {
                newParams.set('brands', params.brands.join(','));
            } else {
                newParams.delete('brands');
            }
        }
        
        if (params.priceRange) {
            newParams.set('minPrice', params.priceRange[0].toString());
            newParams.set('maxPrice', params.priceRange[1].toString());
        }

        if (params.productId !== undefined) {
            if (params.productId) {
                newParams.set('productId', params.productId.toString());
            } else {
                newParams.delete('productId');
            }
        }

        if (params.sortBy !== undefined) {
            if (params.sortBy && params.sortBy !== 'default') {
                newParams.set('sortBy', params.sortBy);
            } else {
                newParams.delete('sortBy');
            }
        }

        if (params.search !== undefined) {
            if (params.search) {
                newParams.set('search', params.search);
            } else {
                newParams.delete('search');
            }
        }

        if (params.view !== undefined) {
            if (params.view === 'list') {
                newParams.set('view', 'list');
            } else {
                newParams.delete('view');
            }
        }

        if (params.page !== undefined) {
            const nextPage = params.page ?? 1;
            if (nextPage > 1) {
                newParams.set('page', nextPage.toString());
            } else {
                newParams.delete('page');
            }
        }

        setSearchParams(newParams);
    };

    return(
        <div className="products-page-container">
            {isCompactLayout && isFilterDrawerOpen && (
                <button
                    className="products-filters-backdrop"
                    onClick={() => setIsFilterDrawerOpen(false)}
                    aria-label="Close filters"
                />
            )}

            <aside className={`products-filters-pane${isCompactLayout ? ' compact' : ''}${isFilterDrawerOpen ? ' open' : ''}`}>
                {isCompactLayout && (
                    <div className="products-filters-pane-header">
                        <h2>Filters</h2>
                        <button
                            className="products-filters-close"
                            onClick={() => setIsFilterDrawerOpen(false)}
                        >
                            Close
                        </button>
                    </div>
                )}

                <FilterSidebar
                    selectedCategories={selectedCategories}
                    setSelectedCategories={handleSetCategories}
                    selectedBrands={selectedBrands}
                    setSelectedBrands={handleSetBrands}
                    priceRange={priceRange}
                    setPriceRange={handleSetPriceRange}
                    productCount={productCount}
                />
            </aside>

            <div className="products-controls-wrapper">
                {isCompactLayout && (
                    <button
                        className="products-filter-toggle"
                        onClick={() => setIsFilterDrawerOpen(true)}
                    >
                        Filters ({productCount})
                    </button>
                )}

                <ProductSorting
                    onSortChange={(newSort) => {
                        setSortBy(newSort);
                        setCurrentPage(1);
                        updateUrlParams({ sortBy: newSort, page: 1 });
                    }}
                    onSearchChange={(newSearch) => {
                        setSearchName(newSearch);
                        setCurrentPage(1);
                        updateUrlParams({ search: newSearch, page: 1 });
                    }}
                    viewMode={viewMode}
                    onViewModeChange={(newViewMode) => {
                        setViewMode(newViewMode);
                        updateUrlParams({ view: newViewMode });
                    }}
                    searchParams={searchParams}
                />
            </div>

            <div className="products-grid-wrapper">
                <ProductsGrid 
                    selectedCategories={selectedCategories}
                    selectedBrands={selectedBrands}
                    priceRange={priceRange}
                    sortBy={sortBy}
                    searchName={searchName}
                    viewMode={viewMode}
                    pageSize={25}
                    enableInfiniteScroll={false}
                    showEndMessage={false}
                    currentPage={currentPage}
                    onPageChange={(nextPage) => {
                        setCurrentPage(nextPage);
                        updateUrlParams({ page: nextPage });
                    }}
                    onProductCountChange={setProductCount}
                    onProductClick={(productId) => {
                        updateUrlParams({ productId });
                    }}
                    onModalClose={() => {
                        updateUrlParams({ productId: null });
                    }}
                    searchParams={searchParams}
                />
            </div>
        </div>
    )
}
