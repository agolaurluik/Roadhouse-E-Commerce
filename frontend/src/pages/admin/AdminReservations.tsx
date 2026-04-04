import { useEffect, useState } from 'react';
import { listActiveReservations } from '../../api/adminApi';
import type { ProductReservationSummary } from '../../api/adminApi';
import './Admin.css';

export function AdminReservations() {
  const [reservations, setReservations] = useState<ProductReservationSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [expandedProduct, setExpandedProduct] = useState<number | null>(null);

  const loadReservations = async () => {
    try {
      setLoading(true);
      setError(null);
      const data = await listActiveReservations();
      setReservations(data);
    } catch (err: unknown) {
      if (err instanceof Error) {
        setError(err.message);
      } else {
        setError('Failed to load reservations');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadReservations();
  }, []);

  const formatDate = (dateString: string) => {
    const date = new Date(dateString);
    return date.toLocaleString('en-GB', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
    });
  };

  const formatTimeRemaining = (expiresAt: string) => {
    const now = new Date();
    const expiry = new Date(expiresAt);
    const diff = expiry.getTime() - now.getTime();
    
    if (diff <= 0) return 'Expired';
    
    const minutes = Math.floor(diff / 60000);
    const seconds = Math.floor((diff % 60000) / 1000);
    return `${minutes}m ${seconds}s`;
  };

  const toggleExpand = (productId: number) => {
    setExpandedProduct(expandedProduct === productId ? null : productId);
  };

  if (loading) {
    return (
      <div className="admin-section">
        <div className="admin-section-header">
          <h2>Stock Reservations</h2>
        </div>
        <p>Loading reservations...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="admin-section">
        <div className="admin-section-header">
          <h2>Stock Reservations</h2>
        </div>
        <div className="error-message">{error}</div>
        <button onClick={loadReservations} className="btn-primary">
          Retry
        </button>
      </div>
    );
  }

  return (
    <div className="admin-section">
      <div className="admin-section-header">
        <h2>Stock Reservations</h2>
        <button onClick={loadReservations} className="btn-secondary">
          Refresh
        </button>
      </div>

      {reservations.length === 0 ? (
        <div className="admin-empty-state">
          <p>No active reservations at this time.</p>
        </div>
      ) : (
        <div className="reservations-list">
          {reservations.map((summary) => (
            <div key={summary.productId} className="reservation-card">
              <div 
                className="reservation-summary"
                onClick={() => toggleExpand(summary.productId)}
                style={{ cursor: 'pointer' }}
              >
                <div className="reservation-product-info">
                  <h3>{summary.productName}</h3>
                  <p className="reservation-product-id">Product ID: {summary.productId}</p>
                </div>
                
                <div className="reservation-stats">
                  <div className="reservation-stat">
                    <span className="stat-label">Total Stock</span>
                    <span className="stat-value">{summary.totalStock}</span>
                  </div>
                  <div className="reservation-stat">
                    <span className="stat-label">Reserved</span>
                    <span className="stat-value warning">{summary.activeReservations}</span>
                  </div>
                  <div className="reservation-stat">
                    <span className="stat-label">Available</span>
                    <span className={`stat-value ${summary.availableStock === 0 ? 'error' : 'success'}`}>
                      {summary.availableStock}
                    </span>
                  </div>
                </div>

                <div className="expand-indicator">
                  {expandedProduct === summary.productId ? '▼' : '▶'}
                </div>
              </div>

              {expandedProduct === summary.productId && (
                <div className="reservation-details">
                  <h4>Active Reservations ({summary.reservations.length})</h4>
                  <div className="reservations-table-container">
                    <table className="reservations-table">
                      <thead>
                        <tr>
                          <th>ID</th>
                          <th>Quantity</th>
                          <th>Type</th>
                          <th>Identifier</th>
                          <th>Reserved At</th>
                          <th>Expires At</th>
                          <th>Time Left</th>
                        </tr>
                      </thead>
                      <tbody>
                        {summary.reservations.map((res) => (
                          <tr key={res.reservationId}>
                            <td>{res.reservationId}</td>
                            <td className="qty-cell">{res.quantity}</td>
                            <td>
                              {res.orderId ? (
                                <span className="badge badge-order">Order {res.orderId}</span>
                              ) : (
                                <span className="badge badge-cart">Cart</span>
                              )}
                            </td>
                            <td className="identifier-cell">
                              {res.cartIdentifier || '-'}
                            </td>
                            <td>{formatDate(res.reservedAt)}</td>
                            <td>{formatDate(res.expiresAt)}</td>
                            <td className="time-remaining">
                              {formatTimeRemaining(res.expiresAt)}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
