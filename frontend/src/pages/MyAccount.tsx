import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import {
  disableTwoFactorAuth,
  enableTwoFactorAuth,
  requestPasswordReset,
  verifyTwoFactorAuth,
  type TwoFactorSetupResponse,
} from "../api/api";
import { useAuth } from "../context/AuthContext";
import "./MyAccount.css";

export function MyAccount() {
  const { isAuthenticated, user, setUser } = useAuth();
  const [isTwoFactorEnabled, setIsTwoFactorEnabled] = useState<boolean>(Boolean(user?.twoFactorEnabled));
  const [setupData, setSetupData] = useState<TwoFactorSetupResponse | null>(null);
  const [verificationCode, setVerificationCode] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isPasswordResetSubmitting, setIsPasswordResetSubmitting] = useState(false);
  const [passwordResetCooldownSeconds, setPasswordResetCooldownSeconds] = useState(0);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [passwordResetError, setPasswordResetError] = useState<string | null>(null);
  const [passwordResetSuccess, setPasswordResetSuccess] = useState<string | null>(null);

  useEffect(() => {
    setIsTwoFactorEnabled(Boolean(user?.twoFactorEnabled));
  }, [user?.twoFactorEnabled]);

  useEffect(() => {
    if (passwordResetCooldownSeconds <= 0) {
      return;
    }

    const timeoutId = window.setTimeout(() => {
      setPasswordResetCooldownSeconds((prev) => Math.max(prev - 1, 0));
    }, 1000);

    return () => {
      window.clearTimeout(timeoutId);
    };
  }, [passwordResetCooldownSeconds]);

  const userName = useMemo(() => {
    if (!user) return "Account";
    return `${user.firstName} ${user.lastName}`.trim();
  }, [user]);

  const adminTwoFactorRequired = Boolean(user?.adminTwoFactorRequired);
  const isOAuthUser = Boolean(user?.oauthUser);
  const oauthProviderLabel = user?.oauthProvider?.toUpperCase() === "GOOGLE"
    ? "Google"
    : user?.oauthProvider?.toUpperCase() === "GITHUB"
      ? "GitHub"
      : "your OAuth provider";
  const twoFactorStatusLabel = isOAuthUser ? `Managed by ${oauthProviderLabel}` : isTwoFactorEnabled ? "Enabled" : "Disabled";
  const twoFactorStatusClass = isOAuthUser ? "managed" : isTwoFactorEnabled ? "enabled" : "disabled";
  const isPasswordResetCooldownActive = passwordResetCooldownSeconds > 0;
  const passwordResetCooldownLabel = useMemo(() => {
    const minutes = Math.floor(passwordResetCooldownSeconds / 60);
    const seconds = passwordResetCooldownSeconds % 60;
    return `${minutes}:${seconds.toString().padStart(2, "0")}`;
  }, [passwordResetCooldownSeconds]);

  const updateTwoFactorInContext = (enabled: boolean) => {
    if (!user) return;
    setUser({ ...user, twoFactorEnabled: enabled });
  };

  const handleStartSetup = async () => {
    setError(null);
    setSuccess(null);
    setIsSubmitting(true);

    try {
      const data = await enableTwoFactorAuth();
      setSetupData(data);
      setVerificationCode("");
      setSuccess("Scan the QR code and enter a verification code to finish enabling 2FA.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to start 2FA setup.");
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleVerify = async () => {
    setError(null);
    setSuccess(null);

    const code = verificationCode.trim();
    if (!code) {
      setError("Enter the code from your authenticator app.");
      return;
    }

    setIsSubmitting(true);
    try {
      await verifyTwoFactorAuth(code);
      setIsTwoFactorEnabled(true);
      updateTwoFactorInContext(true);
      setSetupData(null);
      setVerificationCode("");
      setSuccess("Two-factor authentication is now enabled.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to verify 2FA code.");
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleDisable = async () => {
    setError(null);
    setSuccess(null);

    setIsSubmitting(true);
    try {
      await disableTwoFactorAuth();
      setIsTwoFactorEnabled(false);
      updateTwoFactorInContext(false);
      setSetupData(null);
      setVerificationCode("");
      setSuccess("Two-factor authentication has been disabled.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to disable 2FA.");
    } finally {
      setIsSubmitting(false);
    }
  };

  const handlePasswordResetRequest = async () => {
    setPasswordResetError(null);
    setPasswordResetSuccess(null);

    if (!user?.email) {
      setPasswordResetError("We could not determine your account email address.");
      return;
    }

    setIsPasswordResetSubmitting(true);
    try {
      await requestPasswordReset(user.email);
      setPasswordResetSuccess(`Password reset instructions have been sent to ${user.email}.`);
      setPasswordResetCooldownSeconds(60);
    } catch (err) {
      setPasswordResetError(err instanceof Error ? err.message : "Failed to request password reset.");
    } finally {
      setIsPasswordResetSubmitting(false);
    }
  };

  if (!isAuthenticated) {
    return (
      <div className="my-account-page">
        <section className="my-account-hero">
          <div className="my-account-hero-content">
            <h1>My account</h1>
            <p>Manage your account security in one place</p>
          </div>
        </section>

        <section className="my-account-section">
          <div className="my-account-container">
            <article className="my-account-card">
              <h2>Sign in required</h2>
              <p>Please log in to manage your account security settings.</p>
              <Link to="/" className="my-account-link">Go to homepage</Link>
            </article>
          </div>
        </section>
      </div>
    );
  }

  return (
    <div className="my-account-page">
      <section className="my-account-hero">
        <div className="my-account-hero-content">
          <h1>My account</h1>
          <p>Manage your account security in one place</p>
        </div>
      </section>

      <section className="my-account-section">
        <div className="my-account-container my-account-grid">
          <article className="my-account-card">
            <h2>Profile</h2>
            <p className="my-account-name">{userName}</p>
            <p className="my-account-email">{user?.email}</p>
          </article>

          <article className="my-account-card my-account-security-card">
            <div className="my-account-security-title">
              <h2>Two-factor authentication (2FA)</h2>
              <span className={`my-account-status ${twoFactorStatusClass}`}>
                {twoFactorStatusLabel}
              </span>
            </div>

            {adminTwoFactorRequired && !isTwoFactorEnabled && (
              <div className="my-account-alert my-account-alert-error">
                2FA is required to access the admin dashboard.
              </div>
            )}

            {isOAuthUser && (
              <div className="my-account-alert my-account-alert-info">
                This account uses {oauthProviderLabel} sign-in. Two-factor authentication is managed on your {oauthProviderLabel} account, so app-level 2FA settings are unavailable here.
              </div>
            )}

            {!isOAuthUser && !isTwoFactorEnabled && !setupData && (
              <button
                type="button"
                className="my-account-btn"
                onClick={handleStartSetup}
                disabled={isSubmitting}
              >
                {isSubmitting ? "Starting setup..." : "Set up 2FA"}
              </button>
            )}

            {!isOAuthUser && isTwoFactorEnabled && (
              <button
                type="button"
                className="my-account-btn my-account-btn-danger"
                onClick={handleDisable}
                disabled={isSubmitting}
              >
                {isSubmitting ? "Disabling..." : "Disable 2FA"}
              </button>
            )}

            {!isOAuthUser && setupData && !isTwoFactorEnabled && (
              <div className="my-account-setup">
                <p className="my-account-help">Scan this QR code with your authenticator app.</p>

                <div className="my-account-qr-wrapper">
                  <img src={setupData.qrDataUri} alt="2FA setup QR code" className="my-account-qr" />
                </div>

                <p className="my-account-secret">Manual setup key: {setupData.secret}</p>

                <label htmlFor="verificationCode" className="my-account-label">
                  Enter 2FA code
                </label>
                <input
                  id="verificationCode"
                  type="text"
                  value={verificationCode}
                  onChange={(event) => setVerificationCode(event.target.value)}
                  placeholder="123456"
                  className="my-account-input"
                  disabled={isSubmitting}
                />

                {setupData.backupCodes?.length > 0 && (
                  <div className="my-account-backup-codes">
                    <h3>Backup codes</h3>
                    <p>Save these now. Each code can be used once.</p>
                    <ul>
                      {setupData.backupCodes.map((code) => (
                        <li key={code}>{code}</li>
                      ))}
                    </ul>
                  </div>
                )}

                <button
                  type="button"
                  className="my-account-btn"
                  onClick={handleVerify}
                  disabled={isSubmitting || !verificationCode.trim()}
                >
                  {isSubmitting ? "Verifying..." : "Verify and enable 2FA"}
                </button>
              </div>
            )}

            <div className="my-account-divider" />

            <section className="my-account-password-section" aria-labelledby="password-reset-title">
              <h3 id="password-reset-title">Password reset</h3>

              {isOAuthUser ? (
                <div className="my-account-alert my-account-alert-info">
                  Password reset is unavailable for {oauthProviderLabel} sign-in accounts.
                </div>
              ) : (
                <>
                  <p className="my-account-help">
                    Send a secure password reset link to {user?.email}.
                  </p>
                  <button
                    type="button"
                    className="my-account-btn"
                    onClick={handlePasswordResetRequest}
                    disabled={isPasswordResetSubmitting || isPasswordResetCooldownActive}
                  >
                    {isPasswordResetSubmitting
                      ? "Sending reset email..."
                      : isPasswordResetCooldownActive
                        ? `Send again in ${passwordResetCooldownLabel}`
                        : "Send password reset email"}
                  </button>
                  {isPasswordResetCooldownActive && (
                    <p className="my-account-help">
                      Please wait {passwordResetCooldownLabel} before requesting another reset email.
                    </p>
                  )}
                </>
              )}

              {passwordResetError && <div className="my-account-alert my-account-alert-error">{passwordResetError}</div>}
              {passwordResetSuccess && <div className="my-account-alert my-account-alert-success">{passwordResetSuccess}</div>}
            </section>

            {error && <div className="my-account-alert my-account-alert-error">{error}</div>}
            {success && <div className="my-account-alert my-account-alert-success">{success}</div>}
          </article>
        </div>
      </section>
    </div>
  );
}
