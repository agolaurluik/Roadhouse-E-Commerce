import { useCallback, useEffect, useState } from 'react';
import { getFlaggedReviews, deleteReview, type FlaggedReview } from '../../api/adminApi';

export function AdminReviews() {
  const [reviews, setReviews] = useState<FlaggedReview[]>([]);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [deletingId, setDeletingId] = useState<number | null>(null);

  const loadReviews = useCallback(async () => {
    setError('');
    try {
      const data = await getFlaggedReviews();
      setReviews(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load flagged reviews');
      setReviews([]);
    }
  }, []);

  useEffect(() => {
    void loadReviews();
  }, [loadReviews]);

  const handleDelete = async (reviewId: number) => {
    if (!confirm('Are you sure you want to delete this review? This action cannot be undone.')) {
      return;
    }

    setError('');
    setMessage('');
    setDeletingId(reviewId);

    try {
      await deleteReview(reviewId);
      setMessage('Review deleted successfully.');
      await loadReviews();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to delete review');
    } finally {
      setDeletingId(null);
    }
  };

  const calculateHelpfulScore = (review: FlaggedReview) => {
    return review.helpfulCount - review.notHelpfulCount;
  };

  return (
    <section className="admin-card">
      <div className="admin-card-header">
        <h2>Review Moderation <span className="admin-badge">{reviews.length}</span></h2>
        <button 
          className="admin-button-secondary" 
          onClick={() => void loadReviews()}
        >
          Refresh
        </button>
      </div>

      {error && <p className="admin-error">{error}</p>}
      {message && <p className="admin-success">{message}</p>}

      {reviews.length === 0 && !error && (
        <p className="admin-info-message">No flagged reviews at the moment.</p>
      )}

      {reviews.length > 0 && (
        <div className="admin-table-wrapper">
          <table className="admin-table mobile-stack">
            <thead>
              <tr>
                <th>ID</th>
                <th>Product ID</th>
                <th>User</th>
                <th>Rating</th>
                <th>Comment</th>
                <th>Score</th>
                <th>👍 / 👎</th>
                <th>Date</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {reviews.map((review) => {
                const score = calculateHelpfulScore(review);
                return (
                  <tr key={review.id}>
                    <td data-label="ID">{review.id}</td>
                    <td data-label="Product ID">{review.productId}</td>
                    <td data-label="User">{review.userName}</td>
                    <td data-label="Rating">
                      <span className="admin-rating">
                        {'⭐'.repeat(review.rating)}
                      </span>
                    </td>
                    <td data-label="Comment">
                      <div className="admin-review-comment">
                        {review.comment || <em>No comment</em>}
                      </div>
                    </td>
                    <td data-label="Score">
                      <span className={score < 0 ? 'admin-negative-score' : ''}>
                        {score}
                      </span>
                    </td>
                    <td data-label="Helpful / Not">
                      {review.helpfulCount} / {review.notHelpfulCount}
                    </td>
                    <td data-label="Date">
                      {new Date(review.createdAt).toLocaleDateString()}
                    </td>
                    <td data-label="Actions">
                      <button
                        className="admin-button-delete"
                        onClick={() => void handleDelete(review.id)}
                        disabled={deletingId === review.id}
                      >
                        {deletingId === review.id ? 'Deleting...' : 'Delete'}
                      </button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
