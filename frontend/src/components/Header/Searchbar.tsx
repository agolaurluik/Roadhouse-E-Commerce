import { useState, useRef, useEffect } from "react";
import { useNavigate } from "react-router-dom";
import { searchProducts } from "../../api/api";
import type { Product } from "../../interfaces/ProductInterface";
import './Searchbar.css';

export function Searchbar() {
  const navigate = useNavigate();
  const [searchInput, setSearchInput] = useState('');
  const [searchSuggestions, setSearchSuggestions] = useState<Product[]>([]);
  const [showSuggestions, setShowSuggestions] = useState(false);
  const [isSearching, setIsSearching] = useState(false);
  const searchRef = useRef<HTMLDivElement>(null);

  // Handle search input changes with debounce
  useEffect(() => {
    const timer = setTimeout(async () => {
      if (searchInput.trim().length > 0) {
        setIsSearching(true);
        try {
          const result = await searchProducts({
            name: searchInput.trim(),
            size: 5,
            page: 0,
          });
          setSearchSuggestions(result.content);
          setShowSuggestions(true);
        } catch (error) {
          console.error('Search failed:', error);
          setSearchSuggestions([]);
        } finally {
          setIsSearching(false);
        }
      } else {
        setSearchSuggestions([]);
        setShowSuggestions(false);
      }
    }, 300);

    return () => clearTimeout(timer);
  }, [searchInput]);

  // Close suggestions when clicking outside
  useEffect(() => {
    if (!showSuggestions) return;

    const handleClickOutside = (e: MouseEvent) => {
      if (searchRef.current && !searchRef.current.contains(e.target as Node)) {
        setShowSuggestions(false);
      }
    };

    document.addEventListener('click', handleClickOutside);
    return () => document.removeEventListener('click', handleClickOutside);
  }, [showSuggestions]);

  const handleSuggestionClick = (product: Product) => {
    navigate(`/products?productId=${product.id}`);
    setSearchInput('');
    setShowSuggestions(false);
  };

  const handleSearchSubmit = (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (searchInput.trim()) {
      navigate(`/products?search=${encodeURIComponent(searchInput.trim())}`);
      setSearchInput('');
      setShowSuggestions(false);
    }
  };

  return (
    <div className="searchbar-container" ref={searchRef}>
      <form onSubmit={handleSearchSubmit} className="searchbar-form">
        <input
          id="searchbar"
          type="text"
          className="searchbar-field"
          placeholder="Find your guitar or accessories"
          autoComplete="off"
          value={searchInput}
          onChange={(e) => setSearchInput(e.target.value)}
          onFocus={() => searchInput.trim().length > 0 && setShowSuggestions(true)}
        />
        <button className="searchbar-btn" type="submit" aria-label="Search"></button>
      </form>

      {/* Search Suggestions Dropdown */}
      {showSuggestions && (
        <div className="search-suggestions">
          {isSearching ? (
            <div className="suggestion-item loading">
              <span>Searching...</span>
            </div>
          ) : searchSuggestions.length > 0 ? (
            <>
              {searchSuggestions.map((product) => (
                <button
                  key={product.id}
                  className="suggestion-item"
                  onClick={() => handleSuggestionClick(product)}
                >
                  <img 
                    src={product.images?.thumbnail || product.imageUrl} 
                    alt={product.name} 
                    className="suggestion-image"
                    onError={(e) => {
                      (e.target as HTMLImageElement).style.display = 'none';
                    }}
                  />
                  <div className="suggestion-content">
                    <div className="suggestion-name">{product.name}</div>
                    <div className="suggestion-price">${product.salePrice || product.price}</div>
                  </div>
                </button>
              ))}
              <button
                className="suggestion-item view-all"
                onClick={() => handleSearchSubmit({ preventDefault: () => {} } as any)}
              >
                <span>View all results</span>
              </button>
            </>
          ) : (
            <div className="suggestion-item no-results">
              <span>No products found</span>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
