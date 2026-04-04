import { useCallback, useEffect, useRef, useState } from 'react';
import { listUsersPaginated, updateUserRoles } from '../../api/adminApi';
import type { AdminUser, PaginatedUsers } from '../../api/adminApi';

const EDITABLE_ROLES = ['CUSTOMER', 'ADMIN'];
const SUPER_ADMIN_ROLE = 'SUPER_ADMIN';
const PAGE_SIZE = 20;

const normalizeRole = (role: string) => role.toUpperCase().replace('ROLE_', '');

export function AdminUsers() {
  const [data, setData] = useState<PaginatedUsers | null>(null);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');
  const debounceRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const loadUsers = useCallback(async (p: number, q: string) => {
    setError('');
    try {
      const result = await listUsersPaginated(p, PAGE_SIZE, q);
      setData(result);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load users');
      setData(null);
    }
  }, []);

  useEffect(() => {
    void loadUsers(page, debouncedSearch);
  }, [page, debouncedSearch, loadUsers]);

  // Debounce search input
  const handleSearchChange = (value: string) => {
    setSearch(value);
    if (debounceRef.current) clearTimeout(debounceRef.current);
    debounceRef.current = setTimeout(() => {
      setPage(0);
      setDebouncedSearch(value);
    }, 350);
  };

  const toggleRole = async (user: AdminUser, role: string, checked: boolean) => {
    setError('');
    setMessage('');

    const current = new Set((user.roles || []).map(normalizeRole));
    if (current.has(SUPER_ADMIN_ROLE)) {
      return;
    }

    if (checked) current.add(role);
    else current.delete(role);

    const updatedRoles = Array.from(current);

    try {
      await updateUserRoles(user.id, updatedRoles);
      setMessage(`Roles updated for ${user.email}.`);
      await loadUsers(page, debouncedSearch);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update roles');
    }
  };

  const users = data?.content ?? [];
  const totalPages = data?.totalPages ?? 0;
  const totalElements = data?.totalElements ?? 0;

  return (
    <section className="admin-card">
      <div className="admin-card-header">
        <h2>Users & Roles <span className="admin-badge">{totalElements}</span></h2>
      </div>

      {/* Search bar */}
      <div className="admin-search-bar">
        <div className="admin-search-input-wrap">
          <input
            className="admin-search-input"
            type="text"
            placeholder="Search by name, email, phone, or ID..."
            value={search}
            onChange={(e) => handleSearchChange(e.target.value)}
          />
          {search && (
            <button
              className="admin-search-clear"
              onClick={() => handleSearchChange('')}
              title="Clear search"
            >
              ✕
            </button>
          )}
        </div>
      </div>

      {error && <p className="admin-error">{error}</p>}
      {message && <p className="admin-success">{message}</p>}

      <div className="admin-table-wrapper">
        <table className="admin-table mobile-stack">
          <thead>
            <tr>
              <th>ID</th>
              <th>Name</th>
              <th>Email</th>
              <th>Phone</th>
              <th>Roles</th>
              <th>Joined</th>
            </tr>
          </thead>
          <tbody>
            {users.map((user) => {
              const userRoles = new Set((user.roles || []).map(normalizeRole));
              const isSuperAdmin = userRoles.has(SUPER_ADMIN_ROLE);

              return (
                <tr key={user.id}>
                  <td data-label="ID">{user.id}</td>
                  <td data-label="Name">{[user.firstName, user.lastName].filter(Boolean).join(' ') || '-'}</td>
                  <td data-label="Email">{user.email}</td>
                  <td data-label="Phone">{user.phone || '-'}</td>
                  <td data-label="Roles">
                    <div className="admin-role-list">
                      {isSuperAdmin ? (
                        <label key={`${user.id}-${SUPER_ADMIN_ROLE}`}>
                          <input
                            type="checkbox"
                            checked
                            disabled
                          />
                          Super Admin
                        </label>
                      ) : (
                        EDITABLE_ROLES.map((role) => (
                          <label key={`${user.id}-${role}`}>
                            <input
                              type="checkbox"
                              checked={userRoles.has(role)}
                              onChange={(event) => void toggleRole(user, role, event.target.checked)}
                            />
                            {role}
                          </label>
                        ))
                      )}
                    </div>
                  </td>
                  <td data-label="Joined">
                    {user.createdAt
                      ? new Date(user.createdAt).toLocaleDateString()
                      : '-'}
                  </td>
                </tr>
              );
            })}
            {!users.length && (
              <tr>
                <td colSpan={6}>
                  {debouncedSearch ? 'No users match your search.' : 'No users found.'}
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>

      {/* Pagination */}
      {totalPages > 1 && (
        <div className="admin-pagination">
          <button disabled={page === 0} onClick={() => setPage(0)}>
            « First
          </button>
          <button disabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>
            ‹ Prev
          </button>
          <span className="admin-pagination-info">
            Page {page + 1} of {totalPages}
          </span>
          <button disabled={page >= totalPages - 1} onClick={() => setPage((p) => p + 1)}>
            Next ›
          </button>
          <button disabled={page >= totalPages - 1} onClick={() => setPage(totalPages - 1)}>
            Last »
          </button>
        </div>
      )}
    </section>
  );
}