import { useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import {
  bulkUploadProductsWithImages,
  bulkUploadProducts,
  createProduct,
  deleteProduct,
  listBrands,
  listCategories,
  listProductsPaginated,
  updateProduct,
} from '../../api/adminApi';
import type { AdminProduct, AdminProductPayload, BrandItem, CategoryItem } from '../../api/adminApi';

type ProductFormState = {
  name: string;
  description: string;
  price: string;
  stockQuantity: string;
  brandId: string;
  categoryId: string;
  imageUrl: string;
  salePrice: string;
  weight: string;
  dimensions: string;
  specs: string;
};

const EMPTY_FORM: ProductFormState = {
  name: '',
  description: '',
  price: '',
  stockQuantity: '',
  brandId: '',
  categoryId: '',
  imageUrl: '',
  salePrice: '',
  weight: '',
  dimensions: '',
  specs: '',
};

const PRODUCTS_PER_PAGE = 25;

function toPayload(form: ProductFormState): AdminProductPayload {
  return {
    name: form.name.trim(),
    description: form.description.trim() || undefined,
    price: Number(form.price),
    stockQuantity: Number(form.stockQuantity),
    brandId: Number(form.brandId),
    categoryId: Number(form.categoryId),
    imageUrl: form.imageUrl.trim() || undefined,
    salePrice: form.salePrice ? Number(form.salePrice) : undefined,
    weight: form.weight ? Number(form.weight) : undefined,
    dimensions: form.dimensions.trim() || undefined,
    specs: form.specs.trim() || undefined,
  };
}

function toForm(product: AdminProduct): ProductFormState {
  return {
    name: product.name,
    description: product.description || '',
    price: String(product.price ?? ''),
    stockQuantity: String(product.stockQuantity ?? ''),
    brandId: String(product.brandId ?? ''),
    categoryId: String(product.categoryId ?? ''),
    imageUrl: product.imageUrl || '',
    salePrice: product.salePrice !== undefined ? String(product.salePrice) : '',
    weight: product.weight !== undefined ? String(product.weight) : '',
    dimensions: product.dimensions || '',
    specs: product.specs || '',
  };
}

export function AdminProducts() {
  const [products, setProducts] = useState<AdminProduct[]>([]);
  const [totalProductCount, setTotalProductCount] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [hasNextPage, setHasNextPage] = useState(false);
  const [categories, setCategories] = useState<CategoryItem[]>([]);
  const [brands, setBrands] = useState<BrandItem[]>([]);
  const [form, setForm] = useState<ProductFormState>(EMPTY_FORM);
  const [editingId, setEditingId] = useState<number | null>(null);
  const [error, setError] = useState<string>('');
  const [message, setMessage] = useState<string>('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [bulkDataFile, setBulkDataFile] = useState<File | null>(null);
  const [bulkImagesZip, setBulkImagesZip] = useState<File | null>(null);
  const [showForm, setShowForm] = useState(false);
  const [showBulkUpload, setShowBulkUpload] = useState(false);

  // Search & filter state
  const [searchQuery, setSearchQuery] = useState('');
  const [filterBrandId, setFilterBrandId] = useState('');
  const [filterCategoryId, setFilterCategoryId] = useState('');
  const [filterStock, setFilterStock] = useState<'all' | 'in-stock' | 'low-stock' | 'out-of-stock'>('all');
  const [sortField, setSortField] = useState<'name' | 'price' | 'stockQuantity' | 'id'>('id');
  const [sortDirection, setSortDirection] = useState<'asc' | 'desc'>('desc');
  const [currentPage, setCurrentPage] = useState(0);

  const canSubmit = useMemo(() => {
    return Boolean(
      form.name.trim() &&
      form.price &&
      form.stockQuantity &&
      form.brandId &&
      form.categoryId,
    );
  }, [form]);

  // Lookup maps for brand/category names
  const brandMap = useMemo(() => {
    const map = new Map<number, string>();
    brands.forEach((b) => map.set(b.id, b.name));
    return map;
  }, [brands]);

  const categoryMap = useMemo(() => {
    const map = new Map<number, string>();
    categories.forEach((c) => map.set(c.id, c.name));
    return map;
  }, [categories]);

  const visibleProducts = useMemo(() => {
    if (filterStock === 'out-of-stock') {
      return products.filter((p) => p.stockQuantity === 0);
    }
    if (filterStock === 'low-stock') {
      return products.filter((p) => p.stockQuantity > 0 && p.stockQuantity <= 5);
    }
    if (filterStock === 'in-stock') {
      return products.filter((p) => p.stockQuantity > 5);
    }
    return products;
  }, [products, filterStock]);

  const hasActiveFilters = searchQuery || filterBrandId || filterCategoryId || filterStock !== 'all';
  const visibleProductCount = visibleProducts.length;
  const safeTotalProductCount = Number.isFinite(totalProductCount) ? totalProductCount : 0;

  useEffect(() => {
    setCurrentPage(0);
  }, [searchQuery, filterBrandId, filterCategoryId, filterStock, sortField, sortDirection]);

  const loadProducts = async () => {
    setError('');
    try {
      const response = await listProductsPaginated({
        page: currentPage,
        size: PRODUCTS_PER_PAGE,
        name: searchQuery,
        brandId: filterBrandId,
        categoryId: filterCategoryId,
        sortField,
        sortDirection,
      });
      setProducts(response.content);
      setTotalProductCount(response.totalElements);
      setTotalPages(response.totalPages);
      setHasNextPage(!response.isLast);

      if (response.totalPages > 0 && currentPage > response.totalPages - 1) {
        setCurrentPage(response.totalPages - 1);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load admin product data');
    }
  };

  const loadLookups = async () => {
    try {
      const [categoryData, brandData] = await Promise.all([
        listCategories(),
        listBrands(),
      ]);
      setCategories(categoryData);
      setBrands(brandData);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load admin product data');
    }
  };

  useEffect(() => {
    void loadLookups();
  }, []);

  useEffect(() => {
    void loadProducts();
  }, [currentPage, searchQuery, filterBrandId, filterCategoryId, sortField, sortDirection]);

  const resetForm = () => {
    setForm(EMPTY_FORM);
    setEditingId(null);
  };

  const clearFilters = () => {
    setSearchQuery('');
    setFilterBrandId('');
    setFilterCategoryId('');
    setFilterStock('all');
    setSortField('id');
    setSortDirection('desc');
  };

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!canSubmit) return;

    setError('');
    setMessage('');
    setIsSubmitting(true);
    try {
      const payload = toPayload(form);
      if (editingId) {
        await updateProduct(editingId, payload);
        setMessage('Product updated successfully.');
      } else {
        await createProduct(payload);
        setMessage('Product created successfully.');
      }
      resetForm();
      setShowForm(false);
      await loadProducts();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save product');
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleEdit = (product: AdminProduct) => {
    setEditingId(product.id);
    setForm(toForm(product));
    setShowForm(true);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleDelete = async (id: number) => {
    if (!window.confirm('Delete this product?')) return;

    setError('');
    setMessage('');
    try {
      await deleteProduct(id);
      setMessage('Product deleted successfully.');
      await loadProducts();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to delete product');
    }
  };

  const handleBulkUpload = async () => {
    if (!bulkDataFile) {
      setError('Select a JSON/CSV data file first.');
      return;
    }

    setIsSubmitting(true);
    setError('');
    setMessage('');
    try {
      if (bulkImagesZip) {
        const result = await bulkUploadProductsWithImages(bulkDataFile, bulkImagesZip);
        const missing = result.missingImages.length
          ? ` Missing images: ${result.missingImages.join(', ')}`
          : '';
        setMessage(`Bulk upload completed: ${result.createdCount} products added.${missing}`);
      } else {
        const uploaded = await bulkUploadProducts(bulkDataFile);
        setMessage(`Bulk upload completed: ${uploaded.length} products added.`);
      }
      await loadProducts();
      setBulkDataFile(null);
      setBulkImagesZip(null);
      setShowBulkUpload(false);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Bulk upload failed');
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleColumnSort = (field: typeof sortField) => {
    if (sortField === field) {
      setSortDirection((prev) => (prev === 'asc' ? 'desc' : 'asc'));
    } else {
      setSortField(field);
      setSortDirection('asc');
    }
  };

  const sortIndicator = (field: typeof sortField) =>
    sortField === field ? (sortDirection === 'asc' ? ' ▲' : ' ▼') : '';

  return (
    <div className="admin-stacked-grid">
      {/* Status messages */}
      {error && <p className="admin-error">{error}</p>}
      {message && <p className="admin-success">{message}</p>}

      {/* Action toolbar */}
      <div className="admin-toolbar">
        <button
          className={showForm ? 'active' : ''}
          onClick={() => {
            setShowForm((prev) => !prev);
            if (showForm) resetForm();
          }}
        >
          {editingId ? '✏️ Editing Product' : showForm ? '✕ Close Form' : '+ Add Product'}
        </button>
        <button
          className={showBulkUpload ? 'active' : ''}
          onClick={() => setShowBulkUpload((prev) => !prev)}
        >
          {showBulkUpload ? '✕ Close Bulk Upload' : '📦 Bulk Upload'}
        </button>
      </div>

      {/* Collapsible product form */}
      {showForm && (
        <section className="admin-card">
          <h2>{editingId ? 'Edit Product' : 'New Product'}</h2>
          <form className="admin-form admin-form-grid" onSubmit={handleSubmit}>
            <div className="admin-form-group admin-form-full">
              <label htmlFor="pName">Name *</label>
              <input
                id="pName"
                placeholder="Product name"
                value={form.name}
                onChange={(event) => setForm((prev) => ({ ...prev, name: event.target.value }))}
              />
            </div>

            <div className="admin-form-group">
              <label htmlFor="pPrice">Price *</label>
              <input
                id="pPrice"
                type="number"
                step="0.01"
                placeholder="0.00"
                value={form.price}
                onChange={(event) => setForm((prev) => ({ ...prev, price: event.target.value }))}
              />
            </div>

            <div className="admin-form-group">
              <label htmlFor="pSalePrice">Sale Price</label>
              <input
                id="pSalePrice"
                type="number"
                step="0.01"
                placeholder="0.00"
                value={form.salePrice}
                onChange={(event) => setForm((prev) => ({ ...prev, salePrice: event.target.value }))}
              />
            </div>

            <div className="admin-form-group">
              <label htmlFor="pStock">Stock Qty *</label>
              <input
                id="pStock"
                type="number"
                placeholder="0"
                value={form.stockQuantity}
                onChange={(event) => setForm((prev) => ({ ...prev, stockQuantity: event.target.value }))}
              />
            </div>

            <div className="admin-form-group">
              <label htmlFor="pWeight">Weight</label>
              <input
                id="pWeight"
                type="number"
                step="0.01"
                placeholder="kg"
                value={form.weight}
                onChange={(event) => setForm((prev) => ({ ...prev, weight: event.target.value }))}
              />
            </div>

            <div className="admin-form-group">
              <label htmlFor="pBrand">Brand *</label>
              <select
                id="pBrand"
                value={form.brandId}
                onChange={(event) => setForm((prev) => ({ ...prev, brandId: event.target.value }))}
              >
                <option value="">Select brand</option>
                {brands.map((brand) => (
                  <option key={brand.id} value={brand.id}>{brand.name}</option>
                ))}
              </select>
            </div>

            <div className="admin-form-group">
              <label htmlFor="pCategory">Category *</label>
              <select
                id="pCategory"
                value={form.categoryId}
                onChange={(event) => setForm((prev) => ({ ...prev, categoryId: event.target.value }))}
              >
                <option value="">Select category</option>
                {categories.map((category) => (
                  <option key={category.id} value={category.id}>{category.name}</option>
                ))}
              </select>
            </div>

            <div className="admin-form-group admin-form-full">
              <label htmlFor="pImage">Image URL</label>
              <input
                id="pImage"
                placeholder="https://..."
                value={form.imageUrl}
                onChange={(event) => setForm((prev) => ({ ...prev, imageUrl: event.target.value }))}
              />
            </div>

            <div className="admin-form-group admin-form-full">
              <label htmlFor="pDimensions">Dimensions</label>
              <input
                id="pDimensions"
                placeholder="e.g. 100x50x25 cm"
                value={form.dimensions}
                onChange={(event) => setForm((prev) => ({ ...prev, dimensions: event.target.value }))}
              />
            </div>

            <div className="admin-form-group admin-form-full">
              <label htmlFor="pDesc">Description</label>
              <textarea
                id="pDesc"
                placeholder="Product description"
                value={form.description}
                onChange={(event) => setForm((prev) => ({ ...prev, description: event.target.value }))}
              />
            </div>

            <div className="admin-form-group admin-form-full">
              <label htmlFor="pSpecs">Specs</label>
              <textarea
                id="pSpecs"
                placeholder="Technical specifications"
                value={form.specs}
                onChange={(event) => setForm((prev) => ({ ...prev, specs: event.target.value }))}
              />
            </div>

            <div className="admin-actions admin-form-full">
              <button disabled={!canSubmit || isSubmitting} type="submit">
                {isSubmitting ? 'Saving...' : editingId ? 'Update Product' : 'Create Product'}
              </button>
              {editingId && (
                <button type="button" className="secondary" onClick={() => { resetForm(); setShowForm(false); }}>Cancel Edit</button>
              )}
            </div>
          </form>
        </section>
      )}

      {/* Collapsible bulk upload */}
      {showBulkUpload && (
        <section className="admin-card">
          <h2>Bulk Upload</h2>
          <div className="admin-form admin-form-grid">
            <div className="admin-form-group">
              <label htmlFor="productBulkFile">Data file (JSON/CSV)</label>
              <input
                id="productBulkFile"
                type="file"
                accept=".json,.csv"
                onChange={(event) => setBulkDataFile(event.target.files?.[0] || null)}
              />
            </div>

            <div className="admin-form-group">
              <label htmlFor="productBulkZip">Images zip (optional)</label>
              <input
                id="productBulkZip"
                type="file"
                accept=".zip"
                onChange={(event) => setBulkImagesZip(event.target.files?.[0] || null)}
              />
            </div>

            <div className="admin-actions admin-form-full">
              <button type="button" onClick={() => void handleBulkUpload()} disabled={!bulkDataFile || isSubmitting}>
                {isSubmitting ? 'Uploading...' : 'Run Bulk Upload'}
              </button>
            </div>
          </div>
        </section>
      )}

      {/* Product list with search & filters */}
      <section className="admin-card">
        <div className="admin-card-header">
          <h2>
            Products
            <span className="admin-badge">{totalProductCount} total</span>
            {hasActiveFilters && (
              <span className="admin-badge">{visibleProductCount} shown</span>
            )}
          </h2>
        </div>

        {/* Search & filter bar */}
        <div className="admin-search-bar">
          <div className="admin-search-input-wrap">
            <input
              type="text"
              placeholder="Search by name or description..."
              value={searchQuery}
              onChange={(event) => setSearchQuery(event.target.value)}
              className="admin-search-input"
            />
            {searchQuery && (
              <button
                className="admin-search-clear"
                onClick={() => setSearchQuery('')}
                title="Clear search"
              >
                ✕
              </button>
            )}
          </div>

          <select
            value={filterBrandId}
            onChange={(event) => setFilterBrandId(event.target.value)}
            title="Filter by brand"
          >
            <option value="">All Brands</option>
            {brands.map((brand) => (
              <option key={brand.id} value={brand.id}>{brand.name}</option>
            ))}
          </select>

          <select
            value={filterCategoryId}
            onChange={(event) => setFilterCategoryId(event.target.value)}
            title="Filter by category"
          >
            <option value="">All Categories</option>
            {categories.map((category) => (
              <option key={category.id} value={category.id}>{category.name}</option>
            ))}
          </select>

          <select
            value={filterStock}
            onChange={(event) => setFilterStock(event.target.value as typeof filterStock)}
            title="Filter by stock"
          >
            <option value="all">All Stock</option>
            <option value="in-stock">In Stock (&gt;5)</option>
            <option value="low-stock">Low Stock (1-5)</option>
            <option value="out-of-stock">Out of Stock</option>
          </select>

          {hasActiveFilters && (
            <button className="secondary" onClick={clearFilters} title="Clear all filters">
              Clear Filters
            </button>
          )}
        </div>

        {/* Product table (desktop/tablet wide) */}
        <div className="admin-table-wrapper admin-products-table-wrapper">
          <table className="admin-table">
            <thead>
              <tr>
                <th className="admin-sortable" onClick={() => handleColumnSort('id')}>
                  ID{sortIndicator('id')}
                </th>
                <th className="admin-sortable" onClick={() => handleColumnSort('name')}>
                  Name{sortIndicator('name')}
                </th>
                <th>Brand</th>
                <th>Category</th>
                <th className="admin-sortable" onClick={() => handleColumnSort('price')}>
                  Price{sortIndicator('price')}
                </th>
                <th className="admin-sortable" onClick={() => handleColumnSort('stockQuantity')}>
                  Stock{sortIndicator('stockQuantity')}
                </th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {visibleProducts.map((product) => (
                <tr key={product.id}>
                  <td>{product.id}</td>
                  <td>
                    <span className="admin-product-name">{product.name}</span>
                    {product.salePrice != null && product.salePrice > 0 && (
                      <span className="admin-sale-tag">Sale</span>
                    )}
                  </td>
                  <td>{brandMap.get(product.brandId) ?? product.brandId}</td>
                  <td>{categoryMap.get(product.categoryId) ?? product.categoryId}</td>
                  <td>
                    {product.salePrice != null && product.salePrice > 0 ? (
                      <>
                        <span className="admin-original-price">${product.price.toFixed(2)}</span>
                        {' '}
                        <span className="admin-sale-price">${product.salePrice.toFixed(2)}</span>
                      </>
                    ) : (
                      `$${product.price.toFixed(2)}`
                    )}
                  </td>
                  <td>
                    <span className={
                      product.stockQuantity === 0
                        ? 'admin-stock-out'
                        : product.stockQuantity <= 5
                        ? 'admin-stock-low'
                        : 'admin-stock-ok'
                    }>
                      {product.stockQuantity}
                    </span>
                  </td>
                  <td>
                    <div className="admin-inline-actions">
                      <button onClick={() => handleEdit(product)}>Edit</button>
                      <button className="danger" onClick={() => void handleDelete(product.id)}>Delete</button>
                    </div>
                  </td>
                </tr>
              ))}
              {!visibleProducts.length && (
                <tr>
                  <td colSpan={7}>
                    {hasActiveFilters
                      ? 'No products match your filters.'
                      : 'No products found.'}
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>

        {/* Product list cards (mobile) */}
        <div className="admin-products-mobile-list" aria-label="Products mobile list">
          {visibleProducts.map((product) => (
            <article key={`mobile-${product.id}`} className="admin-products-mobile-card">
              <div className="admin-products-mobile-head">
                <div>
                  <p className="admin-products-mobile-id">#{product.id}</p>
                  <h3>
                    {product.name}
                    {product.salePrice != null && product.salePrice > 0 && (
                      <span className="admin-sale-tag">Sale</span>
                    )}
                  </h3>
                </div>
              </div>

              <div className="admin-products-mobile-meta">
                <p><strong>Brand:</strong> {brandMap.get(product.brandId) ?? product.brandId}</p>
                <p><strong>Category:</strong> {categoryMap.get(product.categoryId) ?? product.categoryId}</p>
                <p>
                  <strong>Price:</strong>{' '}
                  {product.salePrice != null && product.salePrice > 0 ? (
                    <>
                      <span className="admin-original-price">${product.price.toFixed(2)}</span>
                      {' '}
                      <span className="admin-sale-price">${product.salePrice.toFixed(2)}</span>
                    </>
                  ) : (
                    `$${product.price.toFixed(2)}`
                  )}
                </p>
                <p>
                  <strong>Stock:</strong>{' '}
                  <span className={
                    product.stockQuantity === 0
                      ? 'admin-stock-out'
                      : product.stockQuantity <= 5
                      ? 'admin-stock-low'
                      : 'admin-stock-ok'
                  }>
                    {product.stockQuantity}
                  </span>
                </p>
              </div>

              <div className="admin-products-mobile-actions">
                <button onClick={() => handleEdit(product)}>Edit</button>
                <button className="danger" onClick={() => void handleDelete(product.id)}>Delete</button>
              </div>
            </article>
          ))}

          {!visibleProducts.length && (
            <p className="admin-info-message">
              {hasActiveFilters
                ? 'No products match your filters.'
                : 'No products found.'}
            </p>
          )}
        </div>

        {visibleProductCount > 0 && (
          <div className="admin-pagination-info" style={{ marginTop: '0.75rem', textAlign: 'center' }}>
            {filterStock === 'all'
              ? `Showing ${currentPage * PRODUCTS_PER_PAGE + 1}-${Math.min((currentPage + 1) * PRODUCTS_PER_PAGE, safeTotalProductCount)} of ${safeTotalProductCount} total products (${PRODUCTS_PER_PAGE} per page)`
              : `Showing ${visibleProductCount} products on this page with stock filter (${safeTotalProductCount} total in database)`}
          </div>
        )}

        {(totalPages > 1 || currentPage > 0 || hasNextPage) && (
          <div className="admin-pagination">
            <button
              disabled={currentPage === 0}
              onClick={() => setCurrentPage(0)}
              title="First page"
            >
              {'<<'}
            </button>
            <button
              disabled={currentPage === 0}
              onClick={() => setCurrentPage((prev) => Math.max(0, prev - 1))}
            >
              {'< Prev'}
            </button>
            <span className="admin-pagination-info">
              {totalPages > 0 ? `Page ${currentPage + 1} of ${totalPages}` : `Page ${currentPage + 1}`}
            </span>
            <button
              disabled={!hasNextPage && (totalPages > 0 ? currentPage >= totalPages - 1 : true)}
              onClick={() => setCurrentPage((prev) => (totalPages > 0 ? Math.min(totalPages - 1, prev + 1) : prev + 1))}
            >
              {'Next >'}
            </button>
            <button
              disabled={totalPages <= 0 || currentPage >= totalPages - 1}
              onClick={() => setCurrentPage(totalPages - 1)}
              title="Last page"
            >
              {'>>'}
            </button>
          </div>
        )}
      </section>
    </div>
  );
}