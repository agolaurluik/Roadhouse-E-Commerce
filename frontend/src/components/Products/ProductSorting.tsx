import { useState, useEffect } from 'react';
import { Grid3X3, List } from 'lucide-react';
import './ProductSorting.css';

interface ProductSortingProps {
  onSortChange: (sortBy: string) => void;
  onSearchChange: (searchName: string) => void;
  viewMode: 'grid' | 'list';
  onViewModeChange: (viewMode: 'grid' | 'list') => void;
  searchParams?: URLSearchParams;
}

export function ProductSorting({
  onSortChange,
  onSearchChange,
  viewMode,
  onViewModeChange,
  searchParams,
}: ProductSortingProps) {
  const [sortBy, setSortBy] = useState<string>(searchParams?.get('sortBy') || 'default');
  const [searchName, setSearchName] = useState<string>(searchParams?.get('search') || '');

  // Update URL when sort changes
  const handleSortChange = (newSort: string) => {
    setSortBy(newSort);
    onSortChange(newSort);
  };

  // Update URL when search changes
  const handleSearchChange = (newSearch: string) => {
    setSearchName(newSearch);
    onSearchChange(newSearch);
  };

  // Update local state when searchParams change externally
  useEffect(() => {
    const sortParam = searchParams?.get('sortBy');
    const searchParam = searchParams?.get('search');
    
    if (sortParam && sortParam !== sortBy) {
      setSortBy(sortParam);
    }
    if (searchParam && searchParam !== searchName) {
      setSearchName(searchParam);
    }
  }, [searchParams]);

  return (
    <div className="sorting-section">
      <div className="sort-controls">
        <label htmlFor="sort-select">Sort by:</label>
        <select 
          id="sort-select"
          value={sortBy} 
          onChange={(e) => handleSortChange(e.target.value)}
          className="sort-dropdown"
        >
          <option value="default">Default</option>
          <option value="rating">Top Rated</option>
          <option value="price-desc">Price: Descending</option>
          <option value="price-asc">Price: Ascending</option>
          <option value="newest">Newest</option>
        </select>
      </div>

      <div className="view-toggle" role="group" aria-label="View mode">
        <button
          type="button"
          className={`view-toggle-btn ${viewMode === 'grid' ? 'active' : ''}`}
          onClick={() => onViewModeChange('grid')}
          aria-pressed={viewMode === 'grid'}
        >
          <Grid3X3 size={16} />
          <span>Grid</span>
        </button>
        <button
          type="button"
          className={`view-toggle-btn ${viewMode === 'list' ? 'active' : ''}`}
          onClick={() => onViewModeChange('list')}
          aria-pressed={viewMode === 'list'}
        >
          <List size={16} />
          <span>List</span>
        </button>
      </div>

      <div className="search-by-name">
        <input 
          type="text" 
          placeholder="Search by name relevance..."
          value={searchName}
          onChange={(e) => handleSearchChange(e.target.value)}
          className="name-search-input"
        />
      </div>
    </div>
  );
}
