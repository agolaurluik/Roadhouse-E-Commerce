import { X, ShoppingCart, Star, ThumbsUp, ThumbsDown } from 'lucide-react';
import { useState, useEffect } from 'react';
import type { Product } from '../../interfaces/ProductInterface';
import { ImageWithFallback } from '../../ImageWithFallback';
import { addCartItem, fetchCategories, fetchReviews, postReview, searchProducts, voteOnReviewHelpfulness } from '../../api/api';
import { useAuth } from '../../context/AuthContext';
import './ProductDetailModal.css';

interface ProductDetailModalProps {
    product: Product | null;
    isOpen: boolean;
    onClose: () => void;
    onProductUpdate?: (updatedProduct: Product) => void;
    onProductNavigate?: (product: Product) => void;
    currentCartQuantity?: number;
}

interface Review {
    id: number;
    userId: number;
    userName: string;
    rating: number;
    comment: string;
    createdAt: string;
    helpfulCount: number;
    notHelpfulCount: number;
    userVote: boolean | null;
}

export function ProductDetailModal({ product, isOpen, onClose, onProductUpdate, onProductNavigate, currentCartQuantity = 0 }: ProductDetailModalProps) {
    const { isAuthenticated } = useAuth();
    const [userRating, setUserRating] = useState(5);
    const [userComment, setUserComment] = useState('');
    const [hoverRating, setHoverRating] = useState(0);
    const [reviews, setReviews] = useState<Review[]>([]);
    const [isLoadingReviews, setIsLoadingReviews] = useState(false);
    const [isSubmitting, setIsSubmitting] = useState(false);
    const [reviewError, setReviewError] = useState<string | null>(null);
    const [isAdding, setIsAdding] = useState(false);
    const [addToCartError, setAddToCartError] = useState<string | null>(null);
    const [votingReviewId, setVotingReviewId] = useState<number | null>(null);
    const [sortBy, setSortBy] = useState<string>('default');
    const [recommendedProducts, setRecommendedProducts] = useState<Product[]>([]);
    const [isLoadingRecommendations, setIsLoadingRecommendations] = useState(false);
    const [recommendationsError, setRecommendationsError] = useState<string | null>(null);
    const [isCompactViewport, setIsCompactViewport] = useState(false);

    useEffect(() => {
        if (typeof window === 'undefined') {
            return;
        }

        const media = window.matchMedia('(max-width: 768px)');
        const updateViewport = () => setIsCompactViewport(media.matches);
        updateViewport();

        media.addEventListener('change', updateViewport);
        return () => media.removeEventListener('change', updateViewport);
    }, []);

    useEffect(() => {
        if (!isOpen || typeof document === 'undefined') {
            return;
        }

        const body = document.body;
        const html = document.documentElement;
        const scrollY = window.scrollY;
        const scrollbarWidth = window.innerWidth - html.clientWidth;

        const previousBodyOverflow = body.style.overflow;
        const previousBodyPosition = body.style.position;
        const previousBodyTop = body.style.top;
        const previousBodyLeft = body.style.left;
        const previousBodyRight = body.style.right;
        const previousBodyWidth = body.style.width;
        const previousBodyPaddingRight = body.style.paddingRight;
        const previousHtmlOverflow = html.style.overflow;
        const previousHtmlOverscrollBehavior = html.style.overscrollBehavior;

        html.style.overflow = 'hidden';
        html.style.overscrollBehavior = 'none';
        body.style.overflow = 'hidden';
        body.style.position = 'fixed';
        body.style.top = `-${scrollY}px`;
        body.style.left = '0';
        body.style.right = '0';
        body.style.width = '100%';
        if (scrollbarWidth > 0) {
            body.style.paddingRight = `${scrollbarWidth}px`;
        }

        return () => {
            body.style.overflow = previousBodyOverflow;
            body.style.position = previousBodyPosition;
            body.style.top = previousBodyTop;
            body.style.left = previousBodyLeft;
            body.style.right = previousBodyRight;
            body.style.width = previousBodyWidth;
            body.style.paddingRight = previousBodyPaddingRight;
            html.style.overflow = previousHtmlOverflow;
            html.style.overscrollBehavior = previousHtmlOverscrollBehavior;
            window.scrollTo(0, scrollY);
        };
    }, [isOpen]);

    useEffect(() => {
        if (product?.id && isOpen) {
            loadReviews();
        }
    }, [product?.id, isOpen, sortBy]);

    useEffect(() => {
        if (!isOpen || !product?.id || !product.categoryId) {
            setRecommendedProducts([]);
            setRecommendationsError(null);
            return;
        }

        let isCancelled = false;

        const loadRecommendedProducts = async () => {
            setIsLoadingRecommendations(true);
            setRecommendationsError(null);
            try {
                const categories = await fetchCategories();
                const currentCategory = categories.find((category) => category.id === product.categoryId);
                const recommendationCategoryId = currentCategory?.recommendedCategoryId;

                if (!recommendationCategoryId || recommendationCategoryId === product.categoryId) {
                    if (!isCancelled) {
                        setRecommendedProducts([]);
                    }
                    return;
                }

                const recommended = await searchProducts({
                    categoryIds: [recommendationCategoryId],
                    page: 0,
                    size: 6,
                    sortBy: 'newest',
                });

                if (isCancelled) {
                    return;
                }

                setRecommendedProducts(
                    (recommended.content as Product[])
                        .filter((candidate) => candidate.id !== product.id)
                        .slice(0, 6)
                );
            } catch (error) {
                console.error('Failed to load recommended products:', error);
                if (!isCancelled) {
                    setRecommendationsError('Failed to load recommendations.');
                    setRecommendedProducts([]);
                }
            } finally {
                if (!isCancelled) {
                    setIsLoadingRecommendations(false);
                }
            }
        };

        void loadRecommendedProducts();

        return () => {
            isCancelled = true;
        };
    }, [isOpen, product?.id, product?.categoryId]);

    const loadReviews = async () => {
        if (!product?.id) return;
        
        setIsLoadingReviews(true);
        setReviewError(null);
        try {
            const sortParam = sortBy === 'helpful' ? 'helpful' : undefined;
            const data = await fetchReviews(product.id, sortParam);
            setReviews(data);
        } catch (error) {
            console.error('Failed to fetch reviews:', error);
            setReviewError('Failed to load reviews');
            setReviews([]);
        } finally {
            setIsLoadingReviews(false);
        }
    };

    if (!isOpen || !product) return null;

    const discount = product.salePrice
        ? Math.round(((product.price - product.salePrice) / product.price) * 100)
        : 0;

    const specs = product.specs ? (() => {
        try {
            return JSON.parse(product.specs);
        } catch {
            return null;
        }
    })() : null;

    const renderStars = (rating: number = 5) => {
        const roundedRating = Math.round(rating);
        const fullStars = roundedRating;
        const emptyStars = 5 - roundedRating;
        let stars = '';
        
        for (let i = 0; i < fullStars; i++) {
            stars += '★';
        }
        for (let i = 0; i < emptyStars; i++) {
            stars += '☆';
        }
        
        return stars;
    };

    const handleSubmitReview = async () => {
        if (!product?.id || !userComment.trim()) return;
        
        setIsSubmitting(true);
        setReviewError(null);
        try {
            await postReview(product.id, {
                rating: userRating,
                comment: userComment.trim()
            });
            setUserComment('');
            setUserRating(5);
            // Reload reviews to show the new one
            const updatedReviews = await (async () => {
                if (!product?.id) return [];
                try {
                    const data = await fetchReviews(product.id);
                    setReviews(data);
                    return data;
                } catch (error) {
                    console.error('Failed to fetch reviews:', error);
                    return [];
                }
            })();
            
            // Update product with new average rating based on all reviews
            if (updatedReviews.length > 0) {
                const totalRating = updatedReviews.reduce((sum, review) => sum + review.rating, 0);
                const newAverageRating = totalRating / updatedReviews.length;
                
                const updatedProduct: Product = {
                    ...product,
                    averageRating: newAverageRating,
                    ratingCount: updatedReviews.length
                };
                
                onProductUpdate?.(updatedProduct);
            }
        } catch (error) {
            console.error('Failed to submit review:', error);
            const errorMessage = error instanceof Error ? error.message : '';
            if (errorMessage.toLowerCase().includes('only review products you have purchased')) {
                setReviewError('You can only submit a review for products you have purchased.');
            } else if (errorMessage) {
                setReviewError(errorMessage);
            } else {
                setReviewError('Failed to submit review. Please try again.');
            }
        } finally {
            setIsSubmitting(false);
        }
    };

    const formatStockMessage = (message: string) => {
        const match = message.match(/Insufficient stock for (.*): available (\d+), requested (\d+)/i);
        if (!match) return message;
        const [, name, available] = match;
        return `Only ${available} left in stock for ${name}.`;
    };

    const handleAddToCart = async () => {
        if (!product?.id || isAdding) return;
        if (product.stockQuantity <= 0) {
            setAddToCartError('Out of stock.');
            return;
        }
        if (currentCartQuantity >= product.stockQuantity) {
            setAddToCartError('You already have the maximum available quantity in your cart.');
            return;
        }
        try {
            setAddToCartError(null);
            setIsAdding(true);
            await addCartItem(isAuthenticated, { productId: product.id, quantity: 1 });
            setAddToCartError(null);
            window.dispatchEvent(new Event('cart:updated'));
        } catch (error: any) {
            const message = error.message || 'Failed to add item to cart';
            setAddToCartError(formatStockMessage(message));
            console.error('Failed to add item to cart:', error);
        } finally {
            setIsAdding(false);
        }
    };

    const handleVoteHelpfulness = async (reviewId: number, isHelpful: boolean) => {
        if (!isAuthenticated || !product?.id) return;
        try {
            setVotingReviewId(reviewId);
            await voteOnReviewHelpfulness(product.id, reviewId, isHelpful);
            // Reload reviews to reflect the vote
            await loadReviews();
        } catch (error) {
            console.error('Failed to vote on review helpfulness:', error);
        } finally {
            setVotingReviewId(null);
        }
    };

    const handleRecommendedProductClick = (recommendedProduct: Product) => {
        onProductNavigate?.(recommendedProduct);
    };

    return (
        <div className={`product-detail-overlay${isCompactViewport ? ' product-detail-overlay-compact' : ''}`} onClick={onClose}>
            <div className={`product-detail-modal${isCompactViewport ? ' product-detail-modal-compact' : ''}`} onClick={(e) => e.stopPropagation()}>
                <button className="close-button" onClick={onClose}>
                    <X size={24} />
                </button>

                <div className="detail-content">
                    {isCompactViewport && (
                        <div className="detail-mobile-summary">
                            <div className="detail-mobile-summary-head">
                                <h1 className="detail-name">{product.name}</h1>
                                {discount > 0 && (
                                    <span className="detail-mobile-sale-badge">{discount}% OFF</span>
                                )}
                            </div>

                            <div className="detail-rating">
                                {product.averageRating ? (
                                    <>
                                        <div className="detail-rating-stars">
                                            {renderStars(product.averageRating)}
                                        </div>
                                        <span className="detail-rating-value">
                                            {product.averageRating.toFixed(1)} ({product.ratingCount || 0} reviews)
                                        </span>
                                    </>
                                ) : (
                                    <span className="detail-rating-value">No ratings yet</span>
                                )}
                            </div>

                            <div className="detail-price-section">
                                {product.salePrice ? (
                                    <>
                                        <p className="detail-price-original">
                                            ${product.price.toFixed(2)}
                                        </p>
                                        <p className="detail-price-sale">
                                            ${product.salePrice.toFixed(2)}
                                        </p>
                                    </>
                                ) : (
                                    <p className="detail-price">
                                        ${product.price.toFixed(2)}
                                    </p>
                                )}
                            </div>

                            <div className="detail-stock-info">
                                {product.stockQuantity > 0 ? (
                                    <span className="in-stock">
                                        {product.stockQuantity} available
                                    </span>
                                ) : (
                                    <span className="out-of-stock">
                                        Out of Stock
                                    </span>
                                )}
                            </div>

                            <div style={{ display: 'flex', flexDirection: 'column', width: '100%', gap: '0.5rem' }}>
                                {addToCartError && (
                                    <div className="detail-error-message">
                                        <span>{addToCartError}</span>
                                    </div>
                                )}
                                <button
                                    className="btn-add-to-cart-detail"
                                    disabled={product.stockQuantity === 0 || isAdding || currentCartQuantity >= product.stockQuantity}
                                    onClick={handleAddToCart}
                                >
                                    <ShoppingCart size={20} />
                                    {isAdding
                                        ? 'Adding...'
                                        : product.stockQuantity === 0
                                            ? 'Out of Stock'
                                            : currentCartQuantity >= product.stockQuantity
                                                ? 'Limit Reached'
                                                : 'Add to Cart'}
                                </button>
                            </div>
                        </div>
                    )}

                    {/* Image Section */}
                    <div className="detail-image-section">
                        <ImageWithFallback
                            src={product.images?.large || product.imageUrl}
                            alt={product.name}
                            className="detail-image"
                        />
                        {discount > 0 && (
                            <div className="detail-sale-badge">
                                {discount}% OFF
                            </div>
                        )}
                    </div>

                    {/* Info and Reviews Section */}
                    <div className="detail-info-section">
                        <h1 className="detail-name detail-desktop-only">{product.name}</h1>

                        <div className="detail-rating detail-desktop-only">
                            {product.averageRating ? (
                                <>
                                    <div className="detail-rating-stars">
                                        {renderStars(product.averageRating)}
                                    </div>
                                    <span className="detail-rating-value">
                                        {product.averageRating.toFixed(1)} ({product.ratingCount || 0} reviews)
                                    </span>
                                </>
                            ) : (
                                <span className="detail-rating-value">No ratings yet</span>
                            )}
                        </div>

                        <p className="detail-description">{product.description}</p>

                        <div className="detail-specs">
                            <h2>Specifications</h2>
                            {specs && Object.keys(specs).length > 0 ? (
                                <ul>
                                    {Object.entries(specs).map(([key, value]) => (
                                        <li key={key}>
                                            <strong>{key}:</strong>
                                            <span>{String(value)}</span>
                                        </li>
                                    ))}
                                </ul>
                            ) : (
                                <p className="no-specs-message">No detailed specifications added yet.</p>
                            )}
                        </div>

                        {product.weight && (
                            <div className="detail-specs">
                                <ul>
                                    <li>
                                        <strong>Weight:</strong>
                                        <span>{product.weight}</span>
                                    </li>
                                    {product.dimensions && (
                                        <li>
                                            <strong>Dimensions:</strong>
                                            <span>{product.dimensions}</span>
                                        </li>
                                    )}
                                </ul>
                            </div>
                        )}

                        <div className="detail-footer detail-desktop-only">
                            <div className="detail-price-section">
                                {product.salePrice ? (
                                    <>
                                        <p className="detail-price-original">
                                            ${product.price.toFixed(2)}
                                        </p>
                                        <p className="detail-price-sale">
                                            ${product.salePrice.toFixed(2)}
                                        </p>
                                    </>
                                ) : (
                                    <p className="detail-price">
                                        ${product.price.toFixed(2)}
                                    </p>
                                )}
                            </div>

                            <div className="detail-stock-info">
                                {product.stockQuantity > 0 ? (
                                    <span className="in-stock">
                                        {product.stockQuantity} available
                                    </span>
                                ) : (
                                    <span className="out-of-stock">
                                        Out of Stock
                                    </span>
                                )}
                            </div>

                            <div style={{ display: 'flex', flexDirection: 'column', width: '100%', gap: '0.5rem' }}>
                                {addToCartError && (
                                    <div className="detail-error-message">
                                        <span>{addToCartError}</span>
                                    </div>
                                )}
                                <button
                                    className="btn-add-to-cart-detail"
                                    disabled={product.stockQuantity === 0 || isAdding || currentCartQuantity >= product.stockQuantity}
                                    onClick={handleAddToCart}
                                >
                                    <ShoppingCart size={20} />
                                    {isAdding
                                        ? 'Adding...'
                                        : product.stockQuantity === 0
                                            ? 'Out of Stock'
                                            : currentCartQuantity >= product.stockQuantity
                                                ? 'Limit Reached'
                                                : 'Add to Cart'}
                                </button>
                            </div>
                        </div>
                    </div>

                    <div className="detail-recommendations-section">
                        <h2 className="detail-recommendations-title">Recommended from other categories</h2>
                        {isLoadingRecommendations ? (
                            <p className="detail-recommendations-message">Loading recommendations...</p>
                        ) : recommendationsError ? (
                            <p className="detail-recommendations-message">{recommendationsError}</p>
                        ) : recommendedProducts.length === 0 ? (
                            <p className="detail-recommendations-message">No recommendations configured for this category.</p>
                        ) : (
                            <div className="detail-recommendations-grid">
                                {recommendedProducts.map((recommendedProduct) => (
                                    <button
                                        key={recommendedProduct.id}
                                        type="button"
                                        className="detail-recommendation-card"
                                        onClick={() => handleRecommendedProductClick(recommendedProduct)}
                                    >
                                        <ImageWithFallback
                                            src={recommendedProduct.images?.thumbnail || recommendedProduct.imageUrl}
                                            alt={recommendedProduct.name}
                                            className="detail-recommendation-image"
                                        />
                                        <div className="detail-recommendation-content">
                                            <p className="detail-recommendation-name">{recommendedProduct.name}</p>
                                            <div className="detail-recommendation-prices">
                                                {recommendedProduct.salePrice ? (
                                                    <>
                                                        <span className="detail-recommendation-price-original">${recommendedProduct.price.toFixed(2)}</span>
                                                        <span className="detail-recommendation-price-sale">${recommendedProduct.salePrice.toFixed(2)}</span>
                                                    </>
                                                ) : (
                                                    <span className="detail-recommendation-price">${recommendedProduct.price.toFixed(2)}</span>
                                                )}
                                            </div>
                                        </div>
                                    </button>
                                ))}
                            </div>
                        )}
                    </div>

                    {/* Review Section - Fills left space below image */}
                    <div className="review-section">
                        <h2 className="review-section-title">Customer Reviews</h2>
                        <p className="review-eligibility-note">
                            Reviews are submitted by people who have purchased this product.
                        </p>

                        {/* Submit Review Form */}
                        {isAuthenticated ? (
                            <div className="review-form">
                                <h3>Write a Review</h3>
                                <div className="review-form-group">
                                    <label className="review-label">Your Rating</label>
                                    <div className="star-rating-input">
                                        {[1, 2, 3, 4, 5].map((star) => (
                                            <button
                                                key={star}
                                                className={`star-btn ${star <= (hoverRating || userRating) ? 'active' : ''}`}
                                                onClick={() => setUserRating(star)}
                                                onMouseEnter={() => setHoverRating(star)}
                                                onMouseLeave={() => setHoverRating(0)}
                                            >
                                                <Star
                                                    size={24}
                                                    fill={star <= (hoverRating || userRating) ? 'currentColor' : 'none'}
                                                />
                                            </button>
                                        ))}
                                    </div>
                                </div>

                                <div className="review-form-group">
                                    <label htmlFor="review-comment" className="review-label">
                                        Your Comment
                                    </label>
                                    <textarea
                                        id="review-comment"
                                        className="review-textarea"
                                        placeholder="Share your experience with this product..."
                                        value={userComment}
                                        onChange={(e) => setUserComment(e.target.value)}
                                        rows={4}
                                    />
                                </div>

                                {reviewError && (
                                    <p className="review-error" style={{ color: 'red', marginBottom: '10px' }}>
                                        {reviewError}
                                    </p>
                                )}
                                <button
                                    className="btn-submit-review"
                                    onClick={handleSubmitReview}
                                    disabled={!userComment.trim() || isSubmitting}
                                >
                                    {isSubmitting ? 'Submitting...' : 'Submit Review'}
                                </button>
                            </div>
                        ) : (
                            <div className="review-form" style={{ padding: '20px', textAlign: 'center', backgroundColor: '#f5f5f5', borderRadius: '8px' }}>
                                <p style={{ margin: 0, color: '#666' }}>
                                    Please log in to leave a review
                                </p>
                            </div>
                        )}

                        {/* Reviews List */}
                        <div className="reviews-list">
                            <div className="reviews-list-header">
                                <h3>Customer Feedback ({reviews.length})</h3>
                                <div className="sort-reviews">
                                    <label htmlFor="review-sort">Sort by: </label>
                                    <select 
                                        id="review-sort"
                                        value={sortBy} 
                                        onChange={(e) => setSortBy(e.target.value)}
                                        className="sort-select"
                                    >
                                        <option value="default">Most Recent</option>
                                        <option value="helpful">Most Helpful</option>
                                    </select>
                                </div>
                            </div>
                            {isLoadingReviews ? (
                                <p>Loading reviews...</p>
                            ) : reviews.length === 0 ? (
                                <p>No reviews yet. Be the first to review this product!</p>
                            ) : (
                                reviews.map((review) => (
                                <div key={review.id} className="review-item">
                                    <div className="review-header">
                                        <div className="review-author-info">
                                            <h4 className="review-author">{review.userName}</h4>
                                            <span className="review-date">
                                                {new Date(review.createdAt).toLocaleDateString()}
                                            </span>
                                        </div>
                                        <div className="review-rating-stars">
                                            {renderStars(review.rating)}
                                        </div>
                                    </div>
                                    <p className="review-comment">{review.comment}</p>
                                    
                                    {/* Helpfulness Section */}
                                    <div className="review-helpfulness">
                                        <span className="helpfulness-label">Was this helpful?</span>
                                        <div className="helpfulness-buttons">
                                            <button
                                                className={`helpfulness-btn helpful ${review.userVote === true ? 'active' : ''}`}
                                                onClick={() => handleVoteHelpfulness(review.id, true)}
                                                disabled={!isAuthenticated || votingReviewId === review.id}
                                                title={!isAuthenticated ? 'Please log in to vote' : ''}
                                            >
                                                <ThumbsUp size={16} />
                                                <span>{review.helpfulCount}</span>
                                            </button>
                                            <button
                                                className={`helpfulness-btn not-helpful ${review.userVote === false ? 'active' : ''}`}
                                                onClick={() => handleVoteHelpfulness(review.id, false)}
                                                disabled={!isAuthenticated || votingReviewId === review.id}
                                                title={!isAuthenticated ? 'Please log in to vote' : ''}
                                            >
                                                <ThumbsDown size={16} />
                                                <span>{review.notHelpfulCount}</span>
                                            </button>
                                        </div>
                                    </div>
                                </div>
                            )))}
                        </div>
                    </div>
                    </div>
                </div>
            </div>
    );
}
