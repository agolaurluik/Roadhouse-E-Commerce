import "./ContactForm.css"
import { useState, useEffect } from 'react';
import { Mail, Phone, MapPin, Clock } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { submitContactMessage, type ContactMessageRequest } from '../../api/api';

export function ContactForm() {
    const { user, isAuthenticated } = useAuth();
    const [formData, setFormData] = useState<ContactMessageRequest>({
        firstName: '',
        lastName: '',
        email: '',
        queryType: '',
        message: '',
    });
    const [consent, setConsent] = useState(false);
    const [loading, setLoading] = useState(false);
    const [success, setSuccess] = useState(false);
    const [error, setError] = useState('');
    const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

    // Autofill form for authenticated users
    useEffect(() => {
        if (isAuthenticated && user) {
            setFormData(prev => ({
                ...prev,
                firstName: user.firstName || '',
                lastName: user.lastName || '',
                email: user.email || '',
            }));
        }
    }, [isAuthenticated, user]);

    const handleChange = (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
        const { name, value } = e.target;
        setFormData(prev => ({ ...prev, [name]: value }));
        // Clear field error when user starts typing
        if (fieldErrors[name]) {
            setFieldErrors(prev => {
                const newErrors = { ...prev };
                delete newErrors[name];
                return newErrors;
            });
        }
    };

    const handleRadioChange = (e: React.ChangeEvent<HTMLInputElement>) => {
        setFormData(prev => ({ ...prev, queryType: e.target.value }));
        if (fieldErrors.queryType) {
            setFieldErrors(prev => {
                const newErrors = { ...prev };
                delete newErrors.queryType;
                return newErrors;
            });
        }
    };

    const validateForm = (): boolean => {
        const errors: Record<string, string> = {};

        if (!formData.firstName.trim()) {
            errors.firstName = 'First name is required';
        }

        if (!formData.lastName.trim()) {
            errors.lastName = 'Last name is required';
        }

        if (!formData.email.trim()) {
            errors.email = 'Email is required';
        } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(formData.email)) {
            errors.email = 'Please enter a valid email address';
        }

        if (!formData.queryType) {
            errors.queryType = 'Please select a query type';
        }

        if (!formData.message.trim()) {
            errors.message = 'Message is required';
        } else if (formData.message.trim().length < 10) {
            errors.message = 'Message must be at least 10 characters';
        }

        if (!consent) {
            errors.consent = 'You must consent to us contacting you to submit this form';
        }

        setFieldErrors(errors);
        return Object.keys(errors).length === 0;
    };

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        setSuccess(false);

        if (!validateForm()) {
            return;
        }

        setLoading(true);

        try {
            await submitContactMessage(formData);
            setSuccess(true);
            // Reset form
            setFormData({
                firstName: isAuthenticated && user ? user.firstName : '',
                lastName: isAuthenticated && user ? user.lastName : '',
                email: isAuthenticated && user ? user.email : '',
                queryType: '',
                message: '',
            });
            setConsent(false);
            setFieldErrors({});
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Failed to submit message. Please try again.');
        } finally {
            setLoading(false);
        }
    };

    return (
            <div className="contact-info-container">
            <div className="contact">
                <h1>Contact Us</h1>

                {success && (
                    <div style={{
                        padding: '12px',
                        marginBottom: '16px',
                        backgroundColor: '#d4edda',
                        color: '#155724',
                        border: '1px solid #c3e6cb',
                        borderRadius: '4px',
                    }}>
                        Thank you! Your message has been sent successfully. We'll get back to you soon.
                    </div>
                )}

                {error && (
                    <div style={{
                        padding: '12px',
                        marginBottom: '16px',
                        backgroundColor: '#f8d7da',
                        color: '#721c24',
                        border: '1px solid #f5c6cb',
                        borderRadius: '4px',
                    }}>
                        {error}
                    </div>
                )}

                <form noValidate onSubmit={handleSubmit}>
                    <div className="form-group">
                        <label htmlFor="fname">First Name</label>
                        <input
                            type="text"
                            id="fname"
                            name="firstName"
                            value={formData.firstName}
                            onChange={handleChange}
                            required
                            disabled={loading}
                        />
                        {fieldErrors.firstName && (
                            <span className="error-message" aria-live="polite">{fieldErrors.firstName}</span>
                        )}
                    </div>

                    <div className="form-group">
                        <label htmlFor="lname">Last Name</label>
                        <input
                            type="text"
                            id="lname"
                            name="lastName"
                            value={formData.lastName}
                            onChange={handleChange}
                            required
                            disabled={loading}
                        />
                        {fieldErrors.lastName && (
                            <span className="error-message" aria-live="polite">{fieldErrors.lastName}</span>
                        )}
                    </div>

                    <div className="form-group span-all">
                        <label htmlFor="email">Email</label>
                        <input
                            type="email"
                            id="email"
                            name="email"
                            value={formData.email}
                            onChange={handleChange}
                            required
                            disabled={loading}
                        />
                        {fieldErrors.email && (
                            <span className="error-message" aria-live="polite">{fieldErrors.email}</span>
                        )}
                    </div>

                    <fieldset className="span-all">
                        <legend>Query Type</legend>

                        <div className="form-group">
                            <input
                                type="radio"
                                id="general"
                                name="query"
                                value="General Enquiry"
                                checked={formData.queryType === 'General Enquiry'}
                                onChange={handleRadioChange}
                                required
                                disabled={loading}
                            />
                            <label htmlFor="general">General Enquiry</label>
                        </div>

                        <div className="form-group">
                            <input
                                type="radio"
                                id="support"
                                name="query"
                                value="Support Request"
                                checked={formData.queryType === 'Support Request'}
                                onChange={handleRadioChange}
                                required
                                disabled={loading}
                            />
                            <label htmlFor="support">Support Request</label>
                        </div>

                        {fieldErrors.queryType && (
                            <span className="error-message" aria-live="polite">{fieldErrors.queryType}</span>
                        )}
                    </fieldset>

                    <div className="form-group span-all">
                        <label htmlFor="message">Message</label>
                        <textarea
                            name="message"
                            id="message"
                            value={formData.message}
                            onChange={handleChange}
                            required
                            disabled={loading}
                        ></textarea>
                        {fieldErrors.message && (
                            <span className="error-message" aria-live="polite">{fieldErrors.message}</span>
                        )}
                    </div>

                    <div className="form-group span-all">
                        <input
                            type="checkbox"
                            name="consent"
                            id="consent"
                            checked={consent}
                            onChange={(e) => {
                                setConsent(e.target.checked);
                                if (fieldErrors.consent && e.target.checked) {
                                    setFieldErrors(prev => {
                                        const newErrors = { ...prev };
                                        delete newErrors.consent;
                                        return newErrors;
                                    });
                                }
                            }}
                            required
                            disabled={loading}
                        />
                        <label htmlFor="consent">I consent to being contacted by the Team</label>
                        {fieldErrors.consent && (
                            <span className="error-message" aria-live="polite">{fieldErrors.consent}</span>
                        )}
                    </div>

                    <button className="span-all" type="submit" disabled={loading}>
                        {loading ? 'Submitting...' : 'Submit'}
                    </button>
                </form>
            </div>

                                        {/* Contact Info */}
            <div className="contact-info-cards">
              <div className="info-card">
                <div className="info-icon">
                  <Phone />
                </div>
                <div className="info-content">
                                    <h2>Phone</h2>
                  <p>54 54 10 10</p>
                  <p>4242 4242 4242</p>
                </div>
              </div>
              <div className="info-card">
                <div className="info-icon">
                  <Mail />
                </div>
                <div className="info-content">
                                    <h2>Email</h2>
                  <p>info@roadhousestrings.com</p>
                  <p>support@roadhousestrings.com</p>
                </div>
              </div>
              <div className="info-card">
                <div className="info-icon">
                  <MapPin />
                </div>
                <div className="info-content">
                                    <h2>Location</h2>
                  <p>Tartu põik 5</p>
                  <p>Jõhvi, 41537</p>
                </div>
              </div>
              <div className="info-card">
                <div className="info-icon">
                  <Clock />
                </div>
                <div className="info-content">
                                    <h2>Store Hours</h2>
                  <p>Mon-Sat: 10am - 7pm</p>
                  <p>Sunday: 12pm - 5pm</p>
                </div>
              </div>
            </div>
            </div>
        

    );
}