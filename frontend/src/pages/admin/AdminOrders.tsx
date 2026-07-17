import { useCallback, useEffect, useRef, useState } from 'react';
import {
  createDeliveryOption,
  deleteDeliveryOption,
  listAllOrders,
  listDeliveryOptions,
  listRefunds,
  saveDeliveryOption,
  updateOrderStatus,
  updateRefundStatus,
  processManualRefund,
} from '../../api/adminApi';
import type { AdminOrder, AdminRefund, DeliveryOption, PaginatedOrdersResponse, ManualRefundItem } from '../../api/adminApi';
import './Admin.css';

const ORDER_STATUSES = [
  'PENDING_PAYMENT',
  'PAYMENT_SUCCESSFUL',
  'PAYMENT_FAILED',
  'PROCESSING',
  'SHIPPED',
  'DELIVERED',
  'CANCELLED',
  'REFUNDED',
];
const REFUND_STATUSES = ['PENDING', 'SUCCEEDED', 'FAILED'];

function formatMoney(amount?: number, currency?: string) {
  if (amount === undefined || amount === null) return '-';
  const code = currency || 'EUR';
  return new Intl.NumberFormat('en-GB', {
    style: 'currency',
    currency: code,
  }).format(amount);
}

export function AdminOrders() {
  // Orders state (paginated)
  const [ordersResponse, setOrdersResponse] = useState<PaginatedOrdersResponse | null>(null);
  const [ordersLoading, setOrdersLoading] = useState(false);
  const [currentPage, setCurrentPage] = useState(0);
  const [pageSize] = useState(20);
  const [searchQuery, setSearchQuery] = useState('');
  const [filterStatus, setFilterStatus] = useState('');
  const [sortField, setSortField] = useState('createdAt');
  const [sortDirection, setSortDirection] = useState<'asc' | 'desc'>('desc');

  // Debounce timer for search
  const searchTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  // Other state
  const [refunds, setRefunds] = useState<AdminRefund[]>([]);
  const [deliveryOptions, setDeliveryOptions] = useState<DeliveryOption[]>([]);
  const [deliveryDrafts, setDeliveryDrafts] = useState<Record<string, DeliveryOption>>({});
  const [newDeliveryOption, setNewDeliveryOption] = useState<DeliveryOption>({
    id: '',
    name: '',
    eta: '',
    price: 0,
    currency: 'EUR',
  });
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  // Modal state for manual refunds
  const [modalOpen, setModalOpen] = useState(false);
  const [modalOrder, setModalOrder] = useState<AdminOrder | null>(null);
  const [refundType, setRefundType] = useState<'FULL' | 'PARTIAL'>('FULL');
  const [refundQuantities, setRefundQuantities] = useState<Map<number, number>>(new Map());
  const [isProcessing, setIsProcessing] = useState(false);

  const orders: AdminOrder[] = ordersResponse?.content ?? [];
  const totalPages = ordersResponse?.totalPages ?? 0;
  const totalElements = ordersResponse?.totalElements ?? 0;

  const loadOrders = useCallback(async (page: number, search: string, status: string, sort: string) => {
    setOrdersLoading(true);
    try {
      const data = await listAllOrders({
        page,
        size: pageSize,
        search: search || undefined,
        status: status || undefined,
        sort,
      });
      setOrdersResponse(data);
    } catch (err) {
      setError((prev) => prev ? prev + ' | ' : '' + `Orders: ${err instanceof Error ? err.message : 'Unknown error'}`);
      setOrdersResponse(null);
    } finally {
      setOrdersLoading(false);
    }
  }, [pageSize]);

  const loadSupportingData = async () => {
    const errors: string[] = [];

    try {
      setRefunds(await listRefunds());
    } catch (err) {
      errors.push(`Refunds API unavailable: ${err instanceof Error ? err.message : 'Unknown error'}`);
      setRefunds([]);
    }

    try {
      setDeliveryOptions(await listDeliveryOptions());
    } catch (err) {
      errors.push(`Delivery options API unavailable: ${err instanceof Error ? err.message : 'Unknown error'}`);
      setDeliveryOptions([]);
    }

    if (errors.length) {
      setError((prev) => [prev, ...errors].filter(Boolean).join(' | '));
    }
  };

  // Fetch orders when page/sort/status change
  useEffect(() => {
    setError('');
    const sort = `${sortField},${sortDirection}`;
    void loadOrders(currentPage, searchQuery, filterStatus, sort);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [currentPage, sortField, sortDirection, filterStatus]);

  // Debounced search — reset to page 0
  useEffect(() => {
    if (searchTimerRef.current) clearTimeout(searchTimerRef.current);
    searchTimerRef.current = setTimeout(() => {
      setCurrentPage(0);
      const sort = `${sortField},${sortDirection}`;
      void loadOrders(0, searchQuery, filterStatus, sort);
    }, 350);
    return () => {
      if (searchTimerRef.current) clearTimeout(searchTimerRef.current);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [searchQuery]);

  // Load refunds & delivery options once
  useEffect(() => {
    void loadSupportingData();
  }, []);

  useEffect(() => {
    const nextDrafts: Record<string, DeliveryOption> = {};
    for (const option of deliveryOptions) {
      nextDrafts[option.id] = { ...option };
    }
    setDeliveryDrafts(nextDrafts);
  }, [deliveryOptions]);

  const changeOrderStatus = async (orderId: number, status: string, order?: AdminOrder) => {
    if (status === 'REFUNDED') {
      // Open modal for manual refund instead of immediate status change
      const orderToRefund = order || orders.find(o => o.id === orderId);
      if (!orderToRefund) return;
      
      setModalOrder(orderToRefund);
      setRefundType('FULL');
      setRefundQuantities(new Map());
      setModalOpen(true);
      return;
    }

    setError('');
    setMessage('');
    try {
      await updateOrderStatus(orderId, status);
      setMessage('Order status updated.');
      const sort = `${sortField},${sortDirection}`;
      await loadOrders(currentPage, searchQuery, filterStatus, sort);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update order status');
    }
  };

  const handleRefundModalConfirm = async () => {
    if (!modalOrder) return;

    setError('');
    setMessage('');
    setIsProcessing(true);

    try {
      const items: ManualRefundItem[] = [];
      
      if (refundType === 'PARTIAL' && modalOrder.items) {
        refundQuantities.forEach((quantity, itemId) => {
          if (quantity > 0) {
            items.push({
              orderItemId: itemId,
              quantity: quantity,
            });
          }
        });
        
        if (items.length === 0) {
          setError('Please select at least one item with quantity > 0 for partial refund.');
          setIsProcessing(false);
          return;
        }
      }

      const response = await processManualRefund(modalOrder.id, {
        type: refundType,
        items: refundType === 'PARTIAL' ? items : undefined,
      });

      setMessage(`Refund processed: ${formatMoney(response.refundAmount, response.currency)}`);
      
      // Reload orders and refunds first to get updated status
      const sort = `${sortField},${sortDirection}`;
      await loadOrders(currentPage, searchQuery, filterStatus, sort);
      await loadSupportingData();
      
      // Then close modal
      setModalOpen(false);
      setModalOrder(null);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to process refund');
    } finally {
      setIsProcessing(false);
    }
  };

  const handleRefundModalCancel = () => {
    // Revert modal state and close
    setModalOpen(false);
    setModalOrder(null);
    setRefundType('FULL');
    setRefundQuantities(new Map());
  };

  const updateRefundQuantity = (itemId: number, quantity: number, maxQuantity: number) => {
    const newQuantities = new Map(refundQuantities);
    const validQuantity = Math.max(0, Math.min(quantity, maxQuantity));
    
    if (validQuantity > 0) {
      newQuantities.set(itemId, validQuantity);
    } else {
      newQuantities.delete(itemId);
    }
    
    setRefundQuantities(newQuantities);
  };

  const calculateRefundAmount = (): number => {
    if (!modalOrder?.items) return 0;
    
    if (refundType === 'FULL') {
      return modalOrder.items.reduce((sum, item) => sum + (item.unitPrice * item.quantity), 0);
    }
    
    let total = 0;
    refundQuantities.forEach((quantity, itemId) => {
      const item = modalOrder.items?.find(i => i.id === itemId);
      if (item && quantity > 0) {
        total += item.unitPrice * quantity;
      }
    });
    return total;
  };

  const changeRefundStatus = async (refundId: number, status: string) => {
    setError('');
    setMessage('');
    try {
      await updateRefundStatus(refundId, status);
      setMessage('Refund status updated.');
      await loadSupportingData();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update refund status');
    }
  };

  const updateDelivery = async (option: DeliveryOption, patch: Partial<DeliveryOption>) => {
    setError('');
    setMessage('');
    try {
      await saveDeliveryOption({ ...option, ...patch });
      setMessage('Delivery option saved.');
      await loadSupportingData();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save delivery option');
    }
  };

  const createDelivery = async () => {
    setError('');
    setMessage('');

    const payload: DeliveryOption = {
      id: newDeliveryOption.id.trim(),
      name: newDeliveryOption.name.trim(),
      eta: newDeliveryOption.eta.trim(),
      price: Number(newDeliveryOption.price),
      currency: (newDeliveryOption.currency || 'EUR').trim().toUpperCase(),
    };

    if (!payload.id || !payload.name || !payload.eta) {
      setError('ID, name and ETA are required for a delivery option.');
      return;
    }
    if (Number.isNaN(payload.price) || payload.price < 0) {
      setError('Price must be a non-negative number.');
      return;
    }

    try {
      await createDeliveryOption(payload);
      setMessage('Delivery option created.');
      setNewDeliveryOption({ id: '', name: '', eta: '', price: 0, currency: 'EUR' });
      await loadSupportingData();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create delivery option');
    }
  };

  const removeDelivery = async (id: string) => {
    setError('');
    setMessage('');
    try {
      await deleteDeliveryOption(id);
      setMessage('Delivery option removed.');
      await loadSupportingData();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to remove delivery option');
    }
  };

  const formatDeliveryPrice = (price: number, currency: string) => {
    const safePrice = Number(price);
    const normalizedCurrency = (currency || 'EUR').toUpperCase();
    const amount = Number.isFinite(safePrice) ? safePrice.toFixed(2) : '0.00';
    if (normalizedCurrency === 'EUR') {
      return `${amount}€`;
    }
    return `${amount} ${normalizedCurrency}`;
  };

  const handleColumnSort = (field: string) => {
    if (sortField === field) {
      setSortDirection((prev) => (prev === 'asc' ? 'desc' : 'asc'));
    } else {
      setSortField(field);
      setSortDirection('asc');
    }
    setCurrentPage(0);
  };

  const sortIndicator = (field: string) =>
    sortField === field ? (sortDirection === 'asc' ? ' ▲' : ' ▼') : '';

  const clearFilters = () => {
    setSearchQuery('');
    setFilterStatus('');
    setSortField('createdAt');
    setSortDirection('desc');
    setCurrentPage(0);
  };

  const hasActiveFilters = searchQuery || filterStatus;

  const formatDate = (dateStr?: string) => {
    if (!dateStr) return '-';
    try {
      return new Date(dateStr).toLocaleDateString('en-GB', {
        day: '2-digit',
        month: 'short',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
      });
    } catch {
      return dateStr;
    }
  };

  const formatCurrency = (amount?: number, currency?: string) => {
    if (amount == null) return '-';
    const sym = currency === 'EUR' ? '€' : currency === 'USD' ? '$' : (currency ?? '€');
    return `${sym}${amount.toFixed(2)}`;
  };

  return (
    <div className="admin-stacked-grid">
      {error && <p className="admin-error">{error}</p>}
      {message && <p className="admin-success">{message}</p>}

      {/* Orders section */}
      <section className="admin-card">
        <div className="admin-card-header">
          <h2>
            Orders{' '}
            <span className="admin-badge">
              {totalElements}{ordersLoading ? ' …' : ''}
            </span>
          </h2>
        </div>

        {/* Search & filter bar */}
        <div className="admin-search-bar">
          <div className="admin-search-input-wrap">
            <input
              type="text"
              placeholder="Search by order #, email, or name..."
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
            value={filterStatus}
            onChange={(event) => {
              setFilterStatus(event.target.value);
              setCurrentPage(0);
            }}
            title="Filter by status"
          >
            <option value="">All Statuses</option>
            {ORDER_STATUSES.map((status) => (
              <option key={status} value={status}>{status.replace(/_/g, ' ')}</option>
            ))}
          </select>

          {hasActiveFilters && (
            <button className="secondary" onClick={clearFilters} title="Clear all filters">
              Clear Filters
            </button>
          )}
        </div>

        {/* Orders table */}
        <div className="admin-table-wrapper">
          <table className="admin-table mobile-stack">
            <thead>
              <tr>
                <th className="admin-sortable" onClick={() => handleColumnSort('id')}>
                  ID{sortIndicator('id')}
                </th>
                <th className="admin-sortable" onClick={() => handleColumnSort('orderNumber')}>
                  Order #{sortIndicator('orderNumber')}
                </th>
                <th className="admin-sortable" onClick={() => handleColumnSort('email')}>
                  Email{sortIndicator('email')}
                </th>
                <th>Customer</th>
                <th className="admin-sortable" onClick={() => handleColumnSort('status')}>
                  Status{sortIndicator('status')}
                </th>
                <th className="admin-sortable" onClick={() => handleColumnSort('total')}>
                  Total{sortIndicator('total')}
                </th>
                <th className="admin-sortable" onClick={() => handleColumnSort('createdAt')}>
                  Date{sortIndicator('createdAt')}
                </th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {orders.map((order) => (
                <tr key={order.id}>
                  <td data-label="ID">{order.id}</td>
                  <td data-label="Order #"><span className="admin-order-number">{order.orderNumber || '-'}</span></td>
                  <td data-label="Email">{order.email || '-'}</td>
                  <td data-label="Customer">{[order.firstName, order.lastName].filter(Boolean).join(' ') || '-'}</td>
                  <td data-label="Status">
                    <span className={`admin-status admin-status-${order.status?.toLowerCase().replace(/_/g, '-')}`}>
                      {order.status?.replace(/_/g, ' ') ?? '-'}
                    </span>
                  </td>
                  <td data-label="Total">{formatCurrency(order.total, order.currency)}</td>
                  <td data-label="Date">{formatDate(order.createdAt)}</td>
                  <td data-label="Action">
                    <select
                      value={order.status}
                      onChange={(event) => void changeOrderStatus(order.id, event.target.value, order)}
                      disabled={order.status === 'REFUNDED' || order.status === 'CANCELLED' || order.status === 'PARTIALLY_REFUNDED'}
                      className={order.status === 'REFUNDED' || order.status === 'CANCELLED' || order.status === 'PARTIALLY_REFUNDED' ? 'admin-select-locked' : ''}
                    >
                      {ORDER_STATUSES.map((status) => (
                        <option key={status} value={status}>{status.replace(/_/g, ' ')}</option>
                      ))}
                    </select>
                  </td>
                </tr>
              ))}
              {!orders.length && !ordersLoading && (
                <tr>
                  <td colSpan={8}>
                    {hasActiveFilters
                      ? 'No orders match your search.'
                      : 'No orders found.'}
                  </td>
                </tr>
              )}
              {!orders.length && ordersLoading && (
                <tr>
                  <td colSpan={8}>Loading orders...</td>
                </tr>
              )}
            </tbody>
          </table>
        </div>

        {/* Pagination */}
        {totalPages > 1 && (
          <div className="admin-pagination">
            <button
              disabled={currentPage === 0}
              onClick={() => setCurrentPage(0)}
              title="First page"
            >
              ««
            </button>
            <button
              disabled={currentPage === 0}
              onClick={() => setCurrentPage((prev) => Math.max(0, prev - 1))}
            >
              ‹ Prev
            </button>
            <span className="admin-pagination-info">
              Page {currentPage + 1} of {totalPages}
            </span>
            <button
              disabled={currentPage >= totalPages - 1}
              onClick={() => setCurrentPage((prev) => Math.min(totalPages - 1, prev + 1))}
            >
              Next ›
            </button>
            <button
              disabled={currentPage >= totalPages - 1}
              onClick={() => setCurrentPage(totalPages - 1)}
              title="Last page"
            >
              »»
            </button>
          </div>
        )}
      </section>

      {/* Refunds section */}
      <section className="admin-card">
        <h2>Refunds</h2>
        <div className="admin-table-wrapper">
          <table className="admin-table mobile-stack">
            <thead>
              <tr>
                <th>ID</th>
                <th>Date</th>
                <th>Order #</th>
                <th>Method</th>
                <th>Amount</th>
                <th>Status</th>
                <th>Reason</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {refunds.map((refund) => (
                <tr key={refund.id}>
                  <td data-label="ID">{refund.id}</td>
                  <td data-label="Date">{formatDate(refund.createdAt)}</td>
                  <td data-label="Order #">{refund.orderNumber || '-'}</td>
                  <td data-label="Method">{refund.method || '-'}</td>
                  <td data-label="Amount">{formatMoney(refund.amount, refund.currency)}</td>
                  <td data-label="Status">
                    <span className={`status-badge status-${refund.status.toLowerCase()}`}>
                      {refund.status}
                    </span>
                  </td>
                  <td data-label="Reason">{refund.reason || '-'}</td>
                  <td data-label="Action">
                    {refund.status === 'SUCCEEDED' ? (
                      <span className="refund-completed">Refunded</span>
                    ) : (
                      <select
                        value={refund.status}
                        onChange={(event) => void changeRefundStatus(refund.id, event.target.value)}
                      >
                        {REFUND_STATUSES.map((status) => (
                          <option key={status} value={status}>{status}</option>
                        ))}
                      </select>
                    )}
                  </td>
                </tr>
              ))}
              {!refunds.length && (
                <tr>
                  <td colSpan={8}>No refunds available.</td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </section>

      {/* Delivery Options section */}
      <section className="admin-card">
        <h2>Delivery Options</h2>
        <div className="admin-delivery-create">
          <input
            type="text"
            value={newDeliveryOption.id}
            onChange={(event) => setNewDeliveryOption((prev) => ({ ...prev, id: event.target.value }))}
            placeholder="ID (e.g. itella-parcelbox)"
          />
          <input
            type="text"
            value={newDeliveryOption.name}
            onChange={(event) => setNewDeliveryOption((prev) => ({ ...prev, name: event.target.value }))}
            placeholder="Name"
          />
          <input
            type="text"
            value={newDeliveryOption.eta}
            onChange={(event) => setNewDeliveryOption((prev) => ({ ...prev, eta: event.target.value }))}
            placeholder="ETA"
          />
          <input
            type="number"
            step="0.01"
            min="0"
            value={newDeliveryOption.price}
            onChange={(event) => setNewDeliveryOption((prev) => ({ ...prev, price: Number(event.target.value) }))}
            placeholder="Price"
          />
          <input
            type="text"
            maxLength={8}
            value={newDeliveryOption.currency}
            onChange={(event) => setNewDeliveryOption((prev) => ({ ...prev, currency: event.target.value }))}
            placeholder="Currency"
          />
          <button onClick={() => void createDelivery()}>Add Delivery Option</button>
        </div>
        <div className="admin-table-wrapper">
          <table className="admin-table mobile-stack">
            <thead>
              <tr>
                <th>ID</th>
                <th>Name</th>
                <th>ETA</th>
                <th>Price</th>
                <th>Currency</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {deliveryOptions.map((option) => (
                <tr key={option.id}>
                  <td data-label="ID">{option.id}</td>
                  <td data-label="Name">
                    <input
                      type="text"
                      value={deliveryDrafts[option.id]?.name ?? option.name}
                      onChange={(event) =>
                        setDeliveryDrafts((prev) => ({
                          ...prev,
                          [option.id]: {
                            ...(prev[option.id] ?? option),
                            name: event.target.value,
                          },
                        }))
                      }
                    />
                  </td>
                  <td data-label="ETA">
                    <input
                      type="text"
                      value={deliveryDrafts[option.id]?.eta ?? option.eta}
                      onChange={(event) =>
                        setDeliveryDrafts((prev) => ({
                          ...prev,
                          [option.id]: {
                            ...(prev[option.id] ?? option),
                            eta: event.target.value,
                          },
                        }))
                      }
                    />
                  </td>
                  <td data-label="Price">
                    <div className="admin-delivery-price-cell">
                      <input
                        type="number"
                        step="0.01"
                        min="0"
                        value={deliveryDrafts[option.id]?.price ?? option.price}
                        onChange={(event) =>
                          setDeliveryDrafts((prev) => ({
                            ...prev,
                            [option.id]: {
                              ...(prev[option.id] ?? option),
                              price: Number(event.target.value),
                            },
                          }))
                        }
                      />
                      <span>{formatDeliveryPrice(deliveryDrafts[option.id]?.price ?? option.price, deliveryDrafts[option.id]?.currency ?? option.currency)}</span>
                    </div>
                  </td>
                  <td data-label="Currency">
                    <input
                      type="text"
                      maxLength={8}
                      value={deliveryDrafts[option.id]?.currency ?? option.currency}
                      onChange={(event) =>
                        setDeliveryDrafts((prev) => ({
                          ...prev,
                          [option.id]: {
                            ...(prev[option.id] ?? option),
                            currency: event.target.value.toUpperCase(),
                          },
                        }))
                      }
                    />
                  </td>
                  <td data-label="Action">
                    <div className="admin-inline-actions">
                      <button
                        onClick={() => {
                          const draft = deliveryDrafts[option.id] ?? option;
                          void updateDelivery(option, {
                            name: draft.name.trim(),
                            eta: draft.eta.trim(),
                            price: Number(draft.price),
                            currency: (draft.currency || 'EUR').trim().toUpperCase(),
                          });
                        }}
                      >
                        Save
                      </button>
                      <button className="danger" onClick={() => void removeDelivery(option.id)}>
                        Remove
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
              {!deliveryOptions.length && (
                <tr>
                  <td colSpan={6}>No delivery options available.</td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </section>

      {/* Manual Refund Modal */}
      {modalOpen && modalOrder && (
        <div className="admin-modal-overlay">
          <div className="admin-modal">
            <div className="admin-modal-header">
              <h3>Process Manual Refund</h3>
              <button 
                className="admin-modal-close" 
                onClick={handleRefundModalCancel}
                disabled={isProcessing}
              >
                ✕
              </button>
            </div>

            <div className="admin-modal-content">
              <div className="admin-modal-section">
                <p><strong>Order:</strong> {modalOrder.orderNumber}</p>
                <p><strong>Total Amount:</strong> {formatCurrency(modalOrder.total, modalOrder.currency)}</p>
              </div>

              <div className="admin-modal-section">
                <p><strong>Refund Type:</strong></p>
                <div className="admin-radio-group">
                  <label>
                    <input
                      type="radio"
                      name="refundType"
                      value="FULL"
                      checked={refundType === 'FULL'}
                      onChange={() => {
                        setRefundType('FULL');
                        setRefundQuantities(new Map());
                      }}
                      disabled={isProcessing}
                    />
                    Full Refund (all items)
                  </label>
                  <label>
                    <input
                      type="radio"
                      name="refundType"
                      value="PARTIAL"
                      checked={refundType === 'PARTIAL'}
                      onChange={() => setRefundType('PARTIAL')}
                      disabled={isProcessing}
                    />
                    Partial Refund (select items)
                  </label>
                </div>
              </div>

              {refundType === 'PARTIAL' && modalOrder.items && (
                <div className="admin-modal-section">
                  <p><strong>Select Items and Quantities to Refund:</strong></p>
                  <div className="admin-items-list">
                    {modalOrder.items.map((item) => {
                      const refundQty = refundQuantities.get(item.id) || 0;
                      return (
                        <div key={item.id} className="admin-item-row">
                          <div className="item-details">
                            <span className="item-name">{item.productName}</span>
                            <span className="item-unit-price">{formatCurrency(item.unitPrice, modalOrder.currency)} each</span>
                          </div>
                          <div className="item-quantity-controls">
                            <label className="quantity-label">Qty (max {item.quantity}):</label>
                            <input
                              type="number"
                              min="0"
                              max={item.quantity}
                              value={refundQty}
                              onChange={(e) => updateRefundQuantity(item.id, parseInt(e.target.value) || 0, item.quantity)}
                              disabled={isProcessing}
                              className="quantity-input"
                            />
                            <span className="item-subtotal">
                              {refundQty > 0 ? formatCurrency(item.unitPrice * refundQty, modalOrder.currency) : '-'}
                            </span>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                </div>
              )}

              <div className="admin-modal-section">
                <p><strong>Refund Amount:</strong></p>
                <p className="refund-amount">{formatCurrency(calculateRefundAmount(), modalOrder.currency)}</p>
              </div>
            </div>

            <div className="admin-modal-footer">
              <button 
                className="secondary"
                onClick={handleRefundModalCancel}
                disabled={isProcessing}
              >
                Cancel
              </button>
              <button 
                className="primary"
                onClick={handleRefundModalConfirm}
                disabled={isProcessing || (refundType === 'PARTIAL' && refundQuantities.size === 0)}
              >
                {isProcessing ? 'Processing...' : 'Confirm Refund'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}