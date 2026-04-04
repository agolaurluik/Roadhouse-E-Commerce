import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import {
  createCategory,
  deleteCategory,
  listCategories,
  updateCategory,
} from '../../api/adminApi';
import type { CategoryItem } from '../../api/adminApi';

export function AdminCategories() {
  const [categories, setCategories] = useState<CategoryItem[]>([]);
  const [name, setName] = useState('');
  const [recommendedCategoryId, setRecommendedCategoryId] = useState('');
  const [editingId, setEditingId] = useState<number | null>(null);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  const loadCategories = async () => {
    setError('');
    try {
      setCategories(await listCategories());
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load categories');
    }
  };

  useEffect(() => {
    void loadCategories();
  }, []);

  const reset = () => {
    setName('');
    setRecommendedCategoryId('');
    setEditingId(null);
  };

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!name.trim()) return;

    setError('');
    setMessage('');
    try {
      const payload = {
        name: name.trim(),
        recommendedCategoryId: recommendedCategoryId ? Number(recommendedCategoryId) : null,
      };

      if (editingId) {
        await updateCategory(editingId, payload);
        setMessage('Category updated successfully.');
      } else {
        await createCategory(payload);
        setMessage('Category created successfully.');
      }
      reset();
      await loadCategories();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save category');
    }
  };

  const remove = async (id: number) => {
    if (!window.confirm('Delete this category?')) return;

    setError('');
    setMessage('');
    try {
      await deleteCategory(id);
      setMessage('Category deleted successfully.');
      await loadCategories();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to delete category');
    }
  };

  return (
    <div className="admin-section-grid">
      <section className="admin-card">
        <h2>{editingId ? 'Edit Category' : 'Add Category'}</h2>
        <form className="admin-form" onSubmit={submit}>
          <input
            placeholder="Category name"
            value={name}
            onChange={(event) => setName(event.target.value)}
          />
          <select
            value={recommendedCategoryId}
            onChange={(event) => setRecommendedCategoryId(event.target.value)}
          >
            <option value="">No recommendations</option>
            {categories
              .filter((category) => category.id !== editingId)
              .map((category) => (
                <option key={category.id} value={category.id}>
                  {category.name}
                </option>
              ))}
          </select>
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
        <h2>Categories</h2>
        <div className="admin-table-wrapper">
          <table className="admin-table mobile-stack">
            <thead>
              <tr>
                <th>ID</th>
                <th>Name</th>
                <th>Recommended Category</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {categories.map((category) => (
                <tr key={category.id}>
                  <td data-label="ID">{category.id}</td>
                  <td data-label="Name">{category.name}</td>
                  <td data-label="Recommended">
                    {category.recommendedCategoryId
                      ? categories.find((candidate) => candidate.id === category.recommendedCategoryId)?.name || `#${category.recommendedCategoryId}`
                      : '-'}
                  </td>
                  <td data-label="Actions">
                    <div className="admin-inline-actions">
                      <button
                        onClick={() => {
                          setEditingId(category.id);
                          setName(category.name);
                          setRecommendedCategoryId(category.recommendedCategoryId ? String(category.recommendedCategoryId) : '');
                        }}
                      >
                        Edit
                      </button>
                      <button className="danger" onClick={() => void remove(category.id)}>Delete</button>
                    </div>
                  </td>
                </tr>
              ))}
              {!categories.length && (
                <tr>
                  <td colSpan={4}>No categories found.</td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}