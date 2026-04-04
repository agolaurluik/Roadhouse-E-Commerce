import { useEffect, useState } from 'react';
import './FilterSidebar.css';
import { fetchBrands, fetchCategories } from '../../api/api';

interface FilterOption {
  id: number;
  name: string;
  [key: string]: any; // Allow extra properties from API like 'active'
}

interface FilterSidebarProps {
  selectedCategories: number[];
  setSelectedCategories: (categories: number[]) => void;
  selectedBrands: number[];
  setSelectedBrands: (brands: number[]) => void;
  priceRange: [number, number];
  setPriceRange: (range: [number, number]) => void;
  productCount?: number;
}

const fallbackCategories: FilterOption[] = [];
const fallbackBrands: FilterOption[] = [];

export function FilterSidebar({
  selectedCategories,
  setSelectedCategories,
  selectedBrands,
  setSelectedBrands,
  priceRange,
  setPriceRange,
  productCount = 0,
}: FilterSidebarProps) {
  const [categories, setCategories] = useState<FilterOption[]>(fallbackCategories);
  const [brands, setBrands] = useState<FilterOption[]>(fallbackBrands);
  const [categoriesLoaded, setCategoriesLoaded] = useState(false);
  const [brandsLoaded, setBrandsLoaded] = useState(false);
  const [tempPriceRange, setTempPriceRange] = useState<[number, number]>(priceRange);

  useEffect(() => {
    setTempPriceRange(priceRange);
  }, [priceRange]);

  useEffect(() => {
    // Fetch categories
    fetchCategories()
      .then((cats) => {
        console.log('Categories fetched:', cats);
        if (cats && Array.isArray(cats) && cats.length > 0) {
          // Ensure data structure is correct
          const validCats = cats.filter(c => c && typeof c.id === 'number' && typeof c.name === 'string');
          console.log('Valid categories:', validCats);
          setCategories(validCats as FilterOption[]);
        } else {
          console.warn('No categories returned or invalid format');
        }
        setCategoriesLoaded(true);
      })
      .catch((error) => {
        console.error('Failed to fetch categories:', error);
        setCategoriesLoaded(true);
      });

    // Fetch brands
    fetchBrands()
      .then((brs) => {
        console.log('Brands fetched:', brs);
        if (brs && Array.isArray(brs) && brs.length > 0) {
          // Ensure data structure is correct
          const validBrs = brs.filter(b => b && typeof b.id === 'number' && typeof b.name === 'string');
          // Remove duplicates by ID
          const uniqueBrands = Array.from(
            new Map(validBrs.map(b => [b.id, b])).values()
          ) as FilterOption[];
          console.log('Unique brands:', uniqueBrands);
          setBrands(uniqueBrands);
        } else {
          console.warn('No brands returned or invalid format');
        }
        setBrandsLoaded(true);
      })
      .catch((error) => {
        console.error('Failed to fetch brands:', error);
        setBrandsLoaded(true);
      });
  }, []);

  const toggleCategory = (categoryId: number) => {
    if (selectedCategories.includes(categoryId)) {
      setSelectedCategories(selectedCategories.filter(c => c !== categoryId));
    } else {
      setSelectedCategories([...selectedCategories, categoryId]);
    }
  };

  const toggleBrand = (brandId: number) => {
    if (selectedBrands.includes(brandId)) {
      setSelectedBrands(selectedBrands.filter(b => b !== brandId));
    } else {
      setSelectedBrands([...selectedBrands, brandId]);
    }
  };

  const clearFilters = () => {
    setSelectedCategories([]);
    setSelectedBrands([]);
    setPriceRange([0, 3000]);
  };

  return (
    <div className="filter-sidebar">
      <div className="filter-header">
        <h2>Filters ({productCount})</h2>
        <button onClick={clearFilters} className="btn-clear">
          Clear All
        </button>
      </div>

      <div className="filter-sections">
        {/* Category Filter */}
        <div className="filter-section">
          <h3>Category</h3>
          <div className="filter-options">
            {categories.length === 0 && categoriesLoaded && (
              <p style={{ color: '#a3a3a3', fontSize: '0.875rem' }}>No categories available</p>
            )}
            {categories.length === 0 && !categoriesLoaded && (
              <p style={{ color: '#a3a3a3', fontSize: '0.875rem' }}>Loading...</p>
            )}
            {categories.map(category => (
              <div key={category.id} className="filter-option">
                <input
                  type="checkbox"
                  id={`category-${category.id}`}
                  checked={selectedCategories.includes(category.id)}
                  onChange={() => toggleCategory(category.id)}
                />
                <label htmlFor={`category-${category.id}`}>
                  {category.name}
                </label>
              </div>
            ))}
          </div>
        </div>

        {/* Brand Filter */}
        <div className="filter-section">
          <h3>Brand</h3>
          <div className="filter-options">
            {brands.length === 0 && brandsLoaded && (
              <p style={{ color: '#a3a3a3', fontSize: '0.875rem' }}>No brands available</p>
            )}
            {brands.length === 0 && !brandsLoaded && (
              <p style={{ color: '#a3a3a3', fontSize: '0.875rem' }}>Loading...</p>
            )}
            {brands.map(brand => (
              <div key={brand.id} className="filter-option">
                <input
                  type="checkbox"
                  id={`brand-${brand.id}`}
                  checked={selectedBrands.includes(brand.id)}
                  onChange={() => toggleBrand(brand.id)}
                />
                <label htmlFor={`brand-${brand.id}`}>
                  {brand.name}
                </label>
              </div>
            ))}
          </div>
        </div>

        {/* Price Range Filter */}
        <div className="filter-section">
          <h3>Price Range</h3>
          <div className="price-range">
            <div className="price-sliders">
              <input
                type="range"
                min="0"
                max="3000"
                step="50"
                value={tempPriceRange[0]}
                onChange={(e) => setTempPriceRange([parseInt(e.target.value), tempPriceRange[1]])}
                onMouseUp={(e) => setPriceRange([parseInt((e.target as HTMLInputElement).value), tempPriceRange[1]])}
                onTouchEnd={(e) => setPriceRange([parseInt((e.target as HTMLInputElement).value), tempPriceRange[1]])}
                className="price-slider price-slider-min"
              />
              <input
                type="range"
                min="0"
                max="3000"
                step="50"
                value={tempPriceRange[1]}
                onChange={(e) => setTempPriceRange([tempPriceRange[0], parseInt(e.target.value)])}
                onMouseUp={(e) => setPriceRange([tempPriceRange[0], parseInt((e.target as HTMLInputElement).value)])}
                onTouchEnd={(e) => setPriceRange([tempPriceRange[0], parseInt((e.target as HTMLInputElement).value)])}
                className="price-slider price-slider-max"
              />
            </div>
            <div className="price-values">
              <span>${tempPriceRange[0]}</span>
              <span>${tempPriceRange[1]}</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
