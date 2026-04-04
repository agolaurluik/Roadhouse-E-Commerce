import { useCallback, useEffect, useState } from 'react';    
import {
  getContactMessages,
  updateContactMessage,
  deleteContactMessage,
  type ContactMessage,
  type ContactMessagesResponse,
} from '../../api/adminApi';

type FilterType = 'all' | 'unread' | 'resolved' | 'unresolved';

export function AdminContactMessages() {
  const [messages, setMessages] = useState<ContactMessage[]>([]);
  const [currentPage, setCurrentPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalItems, setTotalItems] = useState(0);
  const [search, setSearch] = useState('');
  const [filter, setFilter] = useState<FilterType>('all');
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [loading, setLoading] = useState(false);
  const [selectedMessage, setSelectedMessage] = useState<ContactMessage | null>(null);
  const [adminNotes, setAdminNotes] = useState('');

  const loadMessages = useCallback(async () => {
    setError('');
    setLoading(true);
    try {
      const data: ContactMessagesResponse = await getContactMessages(currentPage, 20, search);
      let filteredMessages = data.messages;

      // Apply client-side filtering
      if (filter === 'unread') {
        filteredMessages = filteredMessages.filter(msg => !msg.isRead);
      } else if (filter === 'resolved') {
        filteredMessages = filteredMessages.filter(msg => msg.isResolved);
      } else if (filter === 'unresolved') {
        filteredMessages = filteredMessages.filter(msg => !msg.isResolved);
      }

      setMessages(filteredMessages);
      setTotalPages(data.totalPages);
      setTotalItems(data.totalItems);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load contact messages');
      setMessages([]);
    } finally {
      setLoading(false);
    }
  }, [currentPage, search, filter]);

  useEffect(() => {
    void loadMessages();
  }, [loadMessages]);

  const handleMarkAsRead = async (msgId: number, isRead: boolean) => {
    setError('');
    setMessage('');
    try {
      console.log(`Updating message ${msgId} - isRead: ${isRead}`);
      const updated = await updateContactMessage(msgId, { isRead });
      console.log('Update response:', updated);
      
      if (!updated || !updated.id) {
        console.warn('Invalid response from server, reloading...');
        await loadMessages();
        return;
      }
      
      setMessage(`Message marked as ${isRead ? 'read' : 'unread'}`);
      // Update local state with the new message
      const newMessages = messages.map(m => m.id === msgId ? updated : m);
      setMessages(newMessages);
      
      // If viewing in modal, update the modal as well
      if (selectedMessage?.id === msgId) {
        setSelectedMessage(updated);
      }
    } catch (err) {
      console.error('Error marking message as read:', err);
      setError(err instanceof Error ? err.message : 'Failed to update message');
      // Reload to refresh state from server
      setTimeout(() => void loadMessages(), 500);
    }
  };

  const handleResolve = async (msgId: number, isResolved: boolean) => {
    setError('');
    setMessage('');
    try {
      console.log(`Updating message ${msgId} - isResolved: ${isResolved}`);
      const updated = await updateContactMessage(msgId, { isResolved });
      console.log('Update response:', updated);
      
      if (!updated || !updated.id) {
        console.warn('Invalid response from server, reloading...');
        await loadMessages();
        return;
      }
      
      setMessage(`Message marked as ${isResolved ? 'resolved' : 'unresolved'}`);
      // Update local state with the new message
      const newMessages = messages.map(m => m.id === msgId ? updated : m);
      setMessages(newMessages);
      
      // If viewing in modal, update the modal as well
      if (selectedMessage?.id === msgId) {
        setSelectedMessage(updated);
      }
    } catch (err) {
      console.error('Error marking message as resolved:', err);
      setError(err instanceof Error ? err.message : 'Failed to update message');
      // Reload to refresh state from server
      setTimeout(() => void loadMessages(), 500);
    }
  };

  const handleDelete = async (msgId: number) => {
    if (!confirm('Are you sure you want to delete this message? This action cannot be undone.')) {
      return;
    }

    setError('');
    setMessage('');
    try {
      await deleteContactMessage(msgId);
      setMessage('Message deleted successfully');
      await loadMessages();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to delete message');
    }
  };

  const handleSaveNotes = async (msgId: number) => {
    setError('');
    setMessage('');
    try {
      const updated = await updateContactMessage(msgId, { adminNotes });
      setMessage('Admin notes saved successfully');
      const newMessages = messages.map(m => m.id === msgId ? updated : m);
      setMessages(newMessages);
      setSelectedMessage(updated);
      setAdminNotes('');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save notes');
    }
  };

  const openMessageModal = async (msg: ContactMessage) => {
    setSelectedMessage(msg);
    setAdminNotes(msg.adminNotes || '');
    
    // Auto-mark as read when viewing the message
    if (!msg.isRead) {
      try {
        const updated = await updateContactMessage(msg.id, { isRead: true });
        setMessages(messages.map(m => m.id === msg.id ? updated : m));
        setSelectedMessage(updated);
      } catch (err) {
        console.error('Error marking message as read:', err);
        // Don't block the modal from opening even if marking as read fails
      }
    }
  };

  const closeMessageModal = () => {
    setSelectedMessage(null);
    setAdminNotes('');
  };

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    if (currentPage !== 0) {
      setCurrentPage(0);
      return;
    }
    void loadMessages();
  };

  const getUnreadCount = () => messages.filter(msg => !msg.isRead).length;
  const getUnresolvedCount = () => messages.filter(msg => !msg.isResolved).length;

  return (
    <section className="admin-card">
      <div className="admin-card-header">
        <h2>
          Contact Messages
          <span className="admin-badge">{totalItems}</span>
          {getUnreadCount() > 0 && (
            <span className="admin-badge admin-badge-unread">
              {getUnreadCount()} unread
            </span>
          )}
        </h2>
        <div className="admin-card-actions">
          <button className="admin-button-secondary" onClick={() => void loadMessages()}>
            Refresh
          </button>
        </div>
      </div>

      {/* Filter Tabs */}
      <div className="admin-contact-filters">
        <button
          className={filter === 'all' ? 'admin-button-primary admin-button-compact' : 'admin-button-secondary admin-button-compact'}
          onClick={() => setFilter('all')}
        >
          All ({totalItems})
        </button>
        <button
          className={filter === 'unread' ? 'admin-button-primary admin-button-compact' : 'admin-button-secondary admin-button-compact'}
          onClick={() => setFilter('unread')}
        >
          Unread ({getUnreadCount()})
        </button>
        <button
          className={filter === 'unresolved' ? 'admin-button-primary admin-button-compact' : 'admin-button-secondary admin-button-compact'}
          onClick={() => setFilter('unresolved')}
        >
          Unresolved ({getUnresolvedCount()})
        </button>
        <button
          className={filter === 'resolved' ? 'admin-button-primary admin-button-compact' : 'admin-button-secondary admin-button-compact'}
          onClick={() => setFilter('resolved')}
        >
          Resolved
        </button>
      </div>

      {/* Search */}
      <form onSubmit={handleSearch} className="admin-search-bar">
        <input
          type="text"
          placeholder="Search by name, email, or message..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          className="admin-search-input"
        />
        <button type="submit" className="admin-button-primary">
          Search
        </button>
        {search && (
          <button
            type="button"
            className="admin-button-secondary"
            onClick={() => {
              setSearch('');
              setCurrentPage(0);
            }}
          >
            Clear
          </button>
        )}
      </form>

      {error && <p className="admin-error">{error}</p>}
      {message && <p className="admin-success">{message}</p>}

      {loading && <p className="admin-info-message">Loading...</p>}

      {!loading && messages.length === 0 && !error && (
        <p className="admin-info-message">No contact messages found.</p>
      )}

      {!loading && messages.length > 0 && (
        <div className="admin-table-wrapper">
          <table className="admin-table mobile-stack">
            <thead>
              <tr>
                <th>ID</th>
                <th>Name</th>
                <th>Email</th>
                <th>Query Type</th>
                <th>Message</th>
                <th>Submitted</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {messages.map((msg) => (
                <tr key={msg.id} className={!msg.isRead ? 'admin-row-unread' : ''}>
                  <td data-label="ID">{msg.id}</td>
                  <td data-label="Name">
                    {msg.firstName} {msg.lastName}
                    {msg.userId && <span className="admin-user-id"> (User #{msg.userId})</span>}
                  </td>
                  <td data-label="Email">{msg.email}</td>
                  <td data-label="Query Type">{msg.queryType}</td>
                  <td data-label="Message" className="admin-message-preview">
                    {msg.message}
                  </td>
                  <td data-label="Submitted">{new Date(msg.submittedAt).toLocaleString()}</td>
                  <td data-label="Status">
                    <div className="admin-status-stack">
                      <span className={msg.isRead ? 'admin-status-tag admin-status-positive' : 'admin-status-tag admin-status-negative'}>
                        {msg.isRead ? '✓ Read' : '✉ Unread'}
                      </span>
                      <span className={msg.isResolved ? 'admin-status-tag admin-status-positive' : 'admin-status-tag admin-status-warning'}>
                        {msg.isResolved ? '✓ Resolved' : '⏳ Pending'}
                      </span>
                    </div>
                  </td>
                  <td data-label="Actions">
                    <div className="admin-action-stack">
                      <button
                        className="admin-button-secondary admin-button-compact"
                        onClick={() => handleMarkAsRead(msg.id, !msg.isRead)}
                      >
                        Mark as {msg.isRead ? 'Unread' : 'Read'}
                      </button>
                      <button
                        className="admin-button-primary admin-button-compact"
                        onClick={() => handleResolve(msg.id, !msg.isResolved)}
                      >
                        {msg.isResolved ? 'Unresolve' : 'Resolve'}
                      </button>
                      <button
                        className="admin-button-secondary admin-button-compact"
                        onClick={() => openMessageModal(msg)}
                      >
                        Read
                      </button>
                      <button
                        className="admin-button-danger admin-button-compact"
                        onClick={() => handleDelete(msg.id)}
                      >
                        Delete
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {/* Pagination */}
      {totalPages > 1 && (
        <div className="admin-pagination">
          <button
            className="admin-button-secondary admin-button-compact"
            onClick={() => setCurrentPage(Math.max(0, currentPage - 1))}
            disabled={currentPage === 0}
          >
            Previous
          </button>
          <span className="admin-pagination-info">
            Page {currentPage + 1} of {totalPages}
          </span>
          <button
            className="admin-button-secondary admin-button-compact"
            onClick={() => setCurrentPage(Math.min(totalPages - 1, currentPage + 1))}
            disabled={currentPage >= totalPages - 1}
          >
            Next
          </button>
        </div>
      )}

      {/* Notes Modal */}
      {selectedMessage && (
        <div className="admin-modal-overlay" onClick={closeMessageModal}>
          <div className="admin-modal admin-contact-modal" onClick={(e) => e.stopPropagation()}>
            <div className="admin-modal-header">
              <h3>Message Details - #{selectedMessage.id}</h3>
              <button className="admin-modal-close" onClick={closeMessageModal} aria-label="Close">
                ×
              </button>
            </div>

            <div className="admin-modal-content">
              <div className="admin-modal-section">
              <p>
                <strong>From:</strong> {selectedMessage.firstName} {selectedMessage.lastName}
              </p>
              <p>
                <strong>Email:</strong> {selectedMessage.email}
              </p>
              <p>
                <strong>Query Type:</strong> {selectedMessage.queryType}
              </p>
              <p>
                <strong>Submitted:</strong> {new Date(selectedMessage.submittedAt).toLocaleString()}
              </p>
              <p>
                <strong>Message:</strong>
              </p>
              <p className="admin-contact-message-body">
                {selectedMessage.message}
              </p>
              </div>

              <div className="admin-modal-section">
              <label htmlFor="adminNotes" className="admin-form-label">
                Admin Notes:
              </label>
              <textarea
                id="adminNotes"
                value={adminNotes}
                onChange={(e) => setAdminNotes(e.target.value)}
                rows={5}
                className="admin-contact-notes"
                placeholder="Add internal notes about this message..."
              />
              </div>
            </div>

            <div className="admin-modal-footer">
              <button className="admin-button-secondary" onClick={closeMessageModal}>
                Close
              </button>
              <button className="admin-button-primary" onClick={() => handleSaveNotes(selectedMessage.id)}>
                Save Notes
              </button>
            </div>
          </div>
        </div>
      )}
    </section>
  );
}
