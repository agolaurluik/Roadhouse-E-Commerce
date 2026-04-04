import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import {
  createBrand,
  deleteBrand,
  listBrands,
  updateBrand,
} from '../../api/adminApi';
import type { BrandItem } from '../../api/adminApi';

export function AdminBrands() {
  const [brands, setBrands] = useState<BrandItem[]>([]);
  const [name, setName] = useState('');
  const [editingId, setEditingId] = useState<number | null>(null);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  const loadBrands = async () => {
    setError('');
    try {
      setBrands(await listBrands());
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load brands');
    }
  };

  useEffect(() => {
    void loadBrands();
  }, []);

  const reset = () => {
    setName('');
    setEditingId(null);
  };

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!name.trim()) return;

    setError('');
    setMessage('');
    try {
      if (editingId) {
        await updateBrand(editingId, name.trim());
        setMessage('Brand updated successfully.');
      } else {
        await createBrand(name.trim());
        setMessage('Brand created successfully.');
      }
      reset();
      await loadBrands();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save brand');
    }
  };

  const remove = async (id: number) => {
    if (!window.confirm('Delete this brand?')) return;

    setError('');
    setMessage('');
    try {
      await deleteBrand(id);
      setMessage('Brand deleted successfully.');
      await loadBrands();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to delete brand');
    }
  };

  return (
    <div className="admin-section-grid">
      <section className="admin-card">
        <h2>{editingId ? 'Edit Brand' : 'Add Brand'}</h2>
        <form className="admin-form" onSubmit={submit}>
          <input
            placeholder="Brand name"
            value={name}
            onChange={(event) => setName(event.target.value)}
          />
          <div className="admin-actions">
            <button type="submit">{editingId ? 'Update' : 'Create'}</button>
            {editingId && (
              <button type="button" className="secondary" onClick={reset}>Cancel</button>
            )}
          </div>
        </form>
        {error && <p className="admin-error">{error}</p>}
        {message && <p className="admin-success">{message}</p>}
      </section>

      <section className="admin-card">
        <h2>Brands</h2>
        <div className="admin-table-wrapper">
          <table className="admin-table mobile-stack">
            <thead>
              <tr>
                <th>ID</th>
                <th>Name</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {brands.map((brand) => (
                <tr key={brand.id}>
                  <td data-label="ID">{brand.id}</td>
                  <td data-label="Name">{brand.name}</td>
                  <td data-label="Actions">
                    <div className="admin-inline-actions">
                      <button
                        onClick={() => {
                          setEditingId(brand.id);
                          setName(brand.name);
                        }}
                      >
                        Edit
                      </button>
                      <button className="danger" onClick={() => void remove(brand.id)}>Delete</button>
                    </div>
                  </td>
                </tr>
              ))}
              {!brands.length && (
                <tr>
                  <td colSpan={3}>No brands found.</td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}