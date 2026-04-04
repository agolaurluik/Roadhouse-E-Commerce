import React, { useEffect, useRef, useState } from 'react';
import { X } from 'lucide-react';
import './LoginModal.css';
import { loginUser as apiLoginUser, registerUser as apiRegisterUser, requestPasswordReset } from '../../api/api';
import { BACKEND_BASE_URL } from '../../api/config';
import { useAuth } from '../../context/AuthContext';

// Global grecaptcha typing (loaded via <script src="https://www.google.com/recaptcha/api.js" async defer></script>)
declare global {
    interface Window {
        grecaptcha: any;
    }
}

interface LoginModalProps {
    isOpen: boolean;
    onClose: () => void;
}

function createInitialFormData() {
    return {
        email: "",
        password: "",
        confirmPassword: "",
        firstName: "",
        lastName: "",
        phone: "",
    };
}

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const EMAIL_INPUT_PATTERN = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";
const MIN_PASSWORD_LENGTH = 8;

function getPasswordRequirementsText() {
    return `Password must be at least ${MIN_PASSWORD_LENGTH} characters long.`;
}

export function LoginModal({ isOpen, onClose }: LoginModalProps) {
    const { login } = useAuth();
    const [isLoginMode, setIsLoginMode] = useState(true);
    const [isForgotPasswordMode, setIsForgotPasswordMode] = useState(false);
    const [formData, setFormData] = useState(createInitialFormData());
    const [requiresTwoFactor, setRequiresTwoFactor] = useState(false);
    const [twoFactorCode, setTwoFactorCode] = useState("");
    const [authError, setAuthError] = useState<string | null>(null);
    const [forgotPasswordSuccess, setForgotPasswordSuccess] = useState<string | null>(null);
    const [isSubmitting, setIsSubmitting] = useState(false);
    const [captchaToken, setCaptchaToken] = useState<string | null>(null);
    const [captchaError, setCaptchaError] = useState<string | null>(null);
    const captchaRef = useRef<HTMLDivElement | null>(null);
    const captchaWidgetId = useRef<number | null>(null);

    const recaptchaEnabled = (import.meta.env.VITE_RECAPTCHA_ENABLED ?? 'true') !== 'false';
    const siteKey = import.meta.env.VITE_RECAPTCHA_SITE_KEY || "YOUR_RECAPTCHA_SITE_KEY";

    const validateEmail = (email: string) => EMAIL_PATTERN.test(email.trim());

    const validateAuthForm = () => {
        const trimmedEmail = formData.email.trim();

        if (!trimmedEmail) {
            setAuthError("Email is required.");
            return false;
        }

        if (!validateEmail(trimmedEmail)) {
            setAuthError("Please enter a valid email address.");
            return false;
        }

        if (isLoginMode) {
            if (!formData.password.trim()) {
                setAuthError("Password is required.");
                return false;
            }
            return true;
        }

        const trimmedFirstName = formData.firstName.trim();
        const trimmedLastName = formData.lastName.trim();

        if (!trimmedFirstName || trimmedFirstName.length < 2 || trimmedFirstName.length > 50) {
            setAuthError("First name must be between 2 and 50 characters.");
            return false;
        }

        if (!trimmedLastName || trimmedLastName.length < 2 || trimmedLastName.length > 50) {
            setAuthError("Last name must be between 2 and 50 characters.");
            return false;
        }

        if (formData.password.length < MIN_PASSWORD_LENGTH) {
            setAuthError(getPasswordRequirementsText());
            return false;
        }

        if (formData.password !== formData.confirmPassword) {
            setAuthError("Passwords do not match.");
            return false;
        }

        return true;
    };

    const handleSubmit = async (event: React.FormEvent) => {
        event.preventDefault();

        if (isForgotPasswordMode) {
            await handleForgotPasswordRequest();
            return;
        }

        if (isLoginMode) {
            if (!validateAuthForm()) {
                return;
            }
            await loginUser();
        } else {
            if (!validateAuthForm()) {
                return;
            }
            await registerUser();
        }
    };

    const handleChange = (event: React.ChangeEvent<HTMLInputElement>) => {
        setAuthError(null);
        setForgotPasswordSuccess(null);
        setFormData({
            ...formData,
            [event.target.name]: event.target.value
        });
    };

    const handleTwoFactorCodeChange = (event: React.ChangeEvent<HTMLInputElement>) => {
        setAuthError(null);
        setTwoFactorCode(event.target.value);
    };

    // Render reCAPTCHA widget when modal opens on register view using grecaptcha.ready()
    useEffect(() => {
        if (!isOpen || isLoginMode || !recaptchaEnabled) return;

        // Validate site key configuration early
        if (!siteKey || siteKey === "YOUR_RECAPTCHA_SITE_KEY") {
            setCaptchaError('Captcha site key missing. Set VITE_RECAPTCHA_SITE_KEY in .env');
            return;
        }

        const renderWidget = () => {
            if (!captchaRef.current || captchaWidgetId.current !== null) return;
            try {
                captchaWidgetId.current = window.grecaptcha.render(captchaRef.current, {
                    sitekey: siteKey,
                    callback: (token: string) => {
                        setCaptchaToken(token);
                        setCaptchaError(null);
                    },
                    'error-callback': () => {
                        setCaptchaToken(null);
                        setCaptchaError('Captcha failed to load. Check site key and domain.');
                    },
                    'expired-callback': () => {
                        setCaptchaToken(null);
                        setCaptchaError('Captcha expired. Please tick the checkbox again.');
                    },
                });
            } catch (e) {
                setCaptchaError('Invalid site key or configuration.');
            }
        };

        const readyOrRender = () => {
            if (!window.grecaptcha) return; // script not yet loaded
            if (typeof window.grecaptcha.ready === 'function') {
                window.grecaptcha.ready(renderWidget);
            } else {
                // Fallback: attempt direct render
                renderWidget();
            }
        };

        const timer = setInterval(() => {
            readyOrRender();
            if (captchaWidgetId.current !== null) {
                clearInterval(timer);
            }
        }, 300);

        // Initial attempt
        readyOrRender();

        return () => clearInterval(timer);
    }, [isOpen, isLoginMode, recaptchaEnabled, siteKey]);

    useEffect(() => {
        if (!isOpen) {
            setIsForgotPasswordMode(false);
            setRequiresTwoFactor(false);
            setTwoFactorCode("");
            setAuthError(null);
            setForgotPasswordSuccess(null);
            setIsSubmitting(false);
        }
    }, [isOpen]);

    // Reset captcha on close or after successful submit
    const resetCaptcha = () => {
        if (window.grecaptcha && captchaWidgetId.current !== null) {
            window.grecaptcha.reset(captchaWidgetId.current);
        }
        // Also clear container when switching modes or closing to allow clean re-render
        if (captchaRef.current) {
            captchaRef.current.innerHTML = '';
        }
        captchaWidgetId.current = null;
        setCaptchaToken(null);
        setCaptchaError(null);
    };

    const closeModal = () => {
        resetCaptcha();
        setIsForgotPasswordMode(false);
        setRequiresTwoFactor(false);
        setTwoFactorCode("");
        setAuthError(null);
        setForgotPasswordSuccess(null);
        setIsSubmitting(false);
        onClose();
    };

    const handleBackdropClick = (e: React.MouseEvent) => {
        if (e.target === e.currentTarget) {
            closeModal();
        }
    };

    const loginUser = async () => {
        if (requiresTwoFactor && !twoFactorCode.trim()) {
            setAuthError("Enter your 2FA code to continue.");
            return;
        }

        setIsSubmitting(true);
        setAuthError(null);

        try {
            const response = await apiLoginUser(
                formData.email.trim(),
                formData.password,
                requiresTwoFactor ? twoFactorCode.trim() : undefined
            );

            if (response.requiresTwoFactor) {
                setRequiresTwoFactor(true);
                setTwoFactorCode("");
                return;
            }
            
            if (response.user) {
                login(response.user);
            }
            
            setFormData(createInitialFormData());
            closeModal();

        } catch (err: any) {
            console.error("Login error:", err);
            setAuthError(err.message || "Login failed");
        } finally {
            setIsSubmitting(false);
        }
    };

    const registerUser = async () => {
        setIsSubmitting(true);
        try {
            if (recaptchaEnabled && !captchaToken) {
                setCaptchaError(
                    captchaError || 'Please complete the captcha before signing up.'
                );
                setIsSubmitting(false);
                return;
            }
            const response = await apiRegisterUser({
                firstName: formData.firstName.trim(),
                lastName: formData.lastName.trim(),
                email: formData.email.trim(),
                password: formData.password,
                phone: formData.phone.trim() || undefined,
                captchaToken: captchaToken || undefined,
            });
            
            if (response.user) {
                login(response.user);
            }
            
            setFormData(createInitialFormData());
            closeModal();

        } catch (err: any) {
            console.error("Registration error:", err);
            setAuthError(err.message || "Registration failed");
        } finally {
            setIsSubmitting(false);
        }
    };

    const handleForgotPasswordRequest = async () => {
        const email = formData.email.trim();
        if (!email) {
            setAuthError("Enter your email address to reset your password.");
            return;
        }

        if (!validateEmail(email)) {
            setAuthError("Please enter a valid email address.");
            return;
        }

        setIsSubmitting(true);
        setAuthError(null);
        setForgotPasswordSuccess(null);

        try {
            await requestPasswordReset(email);
            setForgotPasswordSuccess("If an account exists for this email, a password reset link has been sent.");
        } catch (err: any) {
            setAuthError(err?.message || "Failed to request password reset.");
        } finally {
            setIsSubmitting(false);
        }
    };

    if (!isOpen) return null;

    return (
        <div className="modal-overlay" onClick={handleBackdropClick}>
            <div className="modal-content">
                <button className="modal-close" onClick={closeModal}>
                    <X />
                </button>

                <div className="modal-header">
                    <h2>
                        {isForgotPasswordMode
                            ? 'Forgot Password'
                            : isLoginMode
                            ? requiresTwoFactor
                                ? 'Two-Factor Authentication'
                                : 'Welcome Back'
                            : 'Create Account'}
                    </h2>
                    <p>
                        {isForgotPasswordMode
                            ? 'Enter your email and we will send a password reset link.'
                            : isLoginMode
                            ? requiresTwoFactor
                                ? 'Enter your authenticator code or backup code to continue'
                                : 'Sign in to your account'
                            : 'Join the Roadhouse Strings community'}
                    </p>
                </div>

                <form onSubmit={handleSubmit} className="modal-form">
                    {!isLoginMode && !isForgotPasswordMode && (
                        <>
                            <div className="modal-form-row">
                                <div className="modal-form-group">
                                    <label htmlFor="firstName">First Name</label>
                                    <input
                                        type="text"
                                        id="firstName"
                                        name="firstName"
                                        value={formData.firstName}
                                        onChange={handleChange}
                                        minLength={2}
                                        maxLength={50}
                                        required
                                        className="modal-input"
                                    />
                                </div>

                                <div className="modal-form-group">
                                    <label htmlFor="lastName">Last Name</label>
                                    <input
                                        type="text"
                                        id="lastName"
                                        name="lastName"
                                        value={formData.lastName}
                                        onChange={handleChange}
                                        minLength={2}
                                        maxLength={50}
                                        required
                                        className="modal-input"
                                    />
                                </div>
                            </div>

                            <div className="modal-form-group">
                                <label htmlFor="phone">Phone Number</label>
                                <input
                                    type="tel"
                                    id="phone"
                                    name="phone"
                                    value={formData.phone}
                                    onChange={handleChange}
                                    required={false}
                                    className="modal-input"
                                    placeholder="+1 555 123 4567"
                                />
                            </div>

                            <div className="modal-form-group">
                                {recaptchaEnabled && (
                                    <>
                                        <div ref={captchaRef} className="g-recaptcha" data-sitekey={siteKey}></div>
                                        {captchaError && (
                                            <p className="modal-error" style={{ marginTop: '8px' }}>
                                                {captchaError}
                                            </p>
                                        )}
                                    </>
                                )}
                            </div>
                        </>
                    )}

                    {isForgotPasswordMode && (
                        <div className="modal-form-group">
                            <label htmlFor="forgotEmail">Email Address</label>
                            <input
                                type="email"
                                id="forgotEmail"
                                name="email"
                                value={formData.email}
                                onChange={handleChange}
                                required
                                className="modal-input"
                                placeholder="you@example.com"
                                disabled={isSubmitting}
                                pattern={EMAIL_INPUT_PATTERN}
                            />
                            <p className="modal-help">
                                We will email password reset instructions if an account exists.
                            </p>
                        </div>
                    )}

                    {!isForgotPasswordMode && (!isLoginMode || !requiresTwoFactor) && (
                        <>
                            <div className="modal-form-group">
                                <label htmlFor="email">Email Address</label>
                                <input
                                    type="email"
                                    id="email"
                                    name="email"
                                    value={formData.email}
                                    onChange={handleChange}
                                    required
                                    className="modal-input"
                                    placeholder="you@example.com"
                                    disabled={isSubmitting}
                                    pattern={EMAIL_INPUT_PATTERN}
                                />
                            </div>

                            <div className="modal-form-group">
                                <label htmlFor="password">Password</label>
                                {!isLoginMode && (
                                    <p className="modal-password-requirements">{getPasswordRequirementsText()}</p>
                                )}
                                <input
                                    type="password"
                                    id="password"
                                    name="password"
                                    value={formData.password}
                                    onChange={handleChange}
                                    required
                                    className="modal-input"
                                    placeholder="••••••••"
                                    disabled={isSubmitting}
                                    minLength={isLoginMode ? undefined : MIN_PASSWORD_LENGTH}
                                />
                            </div>
                        </>
                    )}

                    {isLoginMode && !isForgotPasswordMode && requiresTwoFactor && (
                        <>
                            <div className="modal-form-group">
                                <label htmlFor="totpCode">2FA Code</label>
                                <input
                                    type="text"
                                    id="totpCode"
                                    name="totpCode"
                                    value={twoFactorCode}
                                    onChange={handleTwoFactorCodeChange}
                                    required
                                    className="modal-input"
                                    placeholder="Enter authenticator or backup code"
                                    disabled={isSubmitting}
                                />
                                <p className="modal-help">Use the code from your authenticator app, or a backup code.</p>
                            </div>

                            <div className="modal-forgot">
                                <button
                                    type="button"
                                    className="modal-toggle-btn"
                                    onClick={() => {
                                        setRequiresTwoFactor(false);
                                        setTwoFactorCode("");
                                        setAuthError(null);
                                    }}
                                    disabled={isSubmitting}
                                >
                                    Use different account
                                </button>
                            </div>
                        </>
                    )}

                    {!isLoginMode && !isForgotPasswordMode && (
                        <div className="modal-form-group">
                            <label htmlFor="confirmPassword">Confirm Password</label>
                            <input
                                type="password"
                                id="confirmPassword"
                                name="confirmPassword"
                                value={formData.confirmPassword}
                                onChange={handleChange}
                                required
                                className="modal-input"
                                placeholder="••••••••"
                                disabled={isSubmitting}
                                minLength={MIN_PASSWORD_LENGTH}
                            />
                        </div>
                    )}

                    {isLoginMode && !isForgotPasswordMode && !requiresTwoFactor && (
                        <div className="modal-forgot">
                            <button
                                type="button"
                                className="modal-toggle-btn"
                                onClick={() => {
                                    setIsForgotPasswordMode(true);
                                    setRequiresTwoFactor(false);
                                    setTwoFactorCode("");
                                    setAuthError(null);
                                    setForgotPasswordSuccess(null);
                                }}
                                disabled={isSubmitting}
                            >
                                Forgot your password?
                            </button>
                        </div>
                    )}

                    {authError && <p className="modal-error">{authError}</p>}
                    {forgotPasswordSuccess && <p className="modal-success">{forgotPasswordSuccess}</p>}

                    <button
                        type="submit"
                        className="modal-submit-btn"
                        disabled={isSubmitting || (isForgotPasswordMode && !formData.email.trim())}
                    >
                        {isForgotPasswordMode
                            ? isSubmitting
                                ? 'Sending...'
                                : 'Send Reset Link'
                            : isLoginMode
                            ? requiresTwoFactor
                                ? isSubmitting
                                    ? 'Verifying...'
                                    : 'Verify and Sign In'
                                : isSubmitting
                                    ? 'Signing In...'
                                    : 'Sign In'
                            : isSubmitting
                                ? 'Creating Account...'
                                : 'Create Account'}
                    </button>
                </form>

                {!isForgotPasswordMode && !(isLoginMode && requiresTwoFactor) && (
                    <>
                        <div className="modal-divider">
                            <span>OR</span>
                        </div>

                        <div className="modal-social-buttons">
                            <button
                                className="social-btn"
                                type="button"
                                disabled={isSubmitting}
                                onClick={() => window.location.href = `${BACKEND_BASE_URL}/oauth2/authorization/google`}
                            >
                                <svg width="20" height="20" viewBox="0 0 20 20" fill="currentColor">
                                    <path d="M19.6 10.23c0-.82-.1-1.42-.25-2.05H10v3.72h5.5c-.15.96-.74 2.31-2.04 3.22v2.45h3.16c1.89-1.73 2.98-4.3 2.98-7.34z" />
                                    <path d="M13.46 15.13c-.83.59-1.96 1-3.46 1-2.64 0-4.88-1.74-5.68-4.15H1.07v2.52C2.72 17.75 6.09 20 10 20c2.7 0 4.96-.89 6.62-2.42l-3.16-2.45z" />
                                    <path d="M3.99 10c0-.69.12-1.35.32-1.97V5.51H1.07A9.973 9.973 0 000 10c0 1.61.39 3.14 1.07 4.49l3.24-2.52c-.2-.62-.32-1.28-.32-1.97z" />
                                    <path d="M10 3.88c1.88 0 3.13.81 3.85 1.48l2.84-2.76C14.96.99 12.7 0 10 0 6.09 0 2.72 2.25 1.07 5.51l3.24 2.52C5.12 5.62 7.36 3.88 10 3.88z" />
                                </svg>
                                Continue with Google
                            </button>
                        </div>
                    </>
                )}

                <div className="modal-footer">
                    <p>
                        {isForgotPasswordMode
                            ? "Remembered your password? "
                            : isLoginMode
                                ? "Don't have an account? "
                                : "Already have an account? "}
                        <button
                            type="button"
                            className="modal-toggle-btn"
                            disabled={isSubmitting}
                            onClick={() => {
                                if (isForgotPasswordMode) {
                                    setIsForgotPasswordMode(false);
                                    setAuthError(null);
                                    setForgotPasswordSuccess(null);
                                    return;
                                }

                                setIsLoginMode(!isLoginMode);
                                setRequiresTwoFactor(false);
                                setTwoFactorCode("");
                                setAuthError(null);
                                setForgotPasswordSuccess(null);
                            }}
                        >
                            {isForgotPasswordMode ? 'Sign in' : isLoginMode ? 'Sign up' : 'Sign in'}
                        </button>
                    </p>
                </div>
            </div>
        </div>
    );
}
