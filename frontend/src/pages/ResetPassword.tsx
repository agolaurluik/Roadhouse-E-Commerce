import { useEffect, useMemo, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { API_BASE_URL } from "../api/config";
import "./ResetPassword.css";

const MIN_PASSWORD_LENGTH = 8;

function getPasswordRequirementsText() {
  return `Password must be at least ${MIN_PASSWORD_LENGTH} characters long.`;
}

export function ResetPassword() {
  const location = useLocation();
  const navigate = useNavigate();
  const { logout } = useAuth();
  const token = useMemo(() => {
    const params = new URLSearchParams(location.search);
    return params.get("token") || "";
  }, [location.search]);

  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [redirectSeconds, setRedirectSeconds] = useState(3);

  useEffect(() => {
    if (!success) return;

    setRedirectSeconds(3);
    const intervalId = window.setInterval(() => {
      setRedirectSeconds((prev) => Math.max(prev - 1, 0));
    }, 1000);
    const timeoutId = window.setTimeout(() => {
      navigate("/");
    }, 3000);

    return () => {
      window.clearInterval(intervalId);
      window.clearTimeout(timeoutId);
    };
  }, [success, navigate]);

  const handleSubmit = async (event: React.FormEvent) => {
    event.preventDefault();
    setError(null);
    setSuccess(null);

    if (!token) {
      setError("Missing reset token. Please use the link from your email.");
      return;
    }

    if (!password || !confirmPassword) {
      setError("Please enter and confirm your new password.");
      return;
    }

    if (password.length < MIN_PASSWORD_LENGTH) {
      setError(getPasswordRequirementsText());
      return;
    }

    if (password !== confirmPassword) {
      setError("Passwords do not match.");
      return;
    }

    setIsSubmitting(true);
    try {
      const res = await fetch(`${API_BASE_URL}/auth/reset-password`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ token, newPassword: password }),
      });

      if (!res.ok) {
        let message = `Request failed with status ${res.status}`;
        try {
          const payload = await res.json();
          message = payload.error || payload.message || message;
        } catch {
          // ignore parse errors
        }
        throw new Error(message);
      }

      setSuccess("Password reset successful. You can now log in.");
      setPassword("");
      setConfirmPassword("");
      logout();
      try {
        await fetch(`${API_BASE_URL}/auth/logout`, {
          method: "POST",
          credentials: "include",
        });
      } catch {
        // Ignore logout failures; the server may have already cleared cookies
      }
    } catch (err) {
      const message = err instanceof Error ? err.message : "Reset failed.";
      setError(message);
    } finally {
      setIsSubmitting(false);
    }
  };

  const formDisabled = isSubmitting || Boolean(success);

  return (
    <div className="reset-password">
      <div className="reset-password__card">
        <h1>Reset password</h1>
        <p>Enter a new password for your account.</p>

        <form onSubmit={handleSubmit} className="reset-password__form">
          <p className="reset-password__requirements">{getPasswordRequirementsText()}</p>

          <label className="reset-password__label">
            New password
            <input
              type="password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              autoComplete="new-password"
              placeholder="New password"
              required
              disabled={formDisabled}
              minLength={MIN_PASSWORD_LENGTH}
            />
          </label>

          <label className="reset-password__label">
            Confirm password
            <input
              type="password"
              value={confirmPassword}
              onChange={(event) => setConfirmPassword(event.target.value)}
              autoComplete="new-password"
              placeholder="Confirm password"
              required
              disabled={formDisabled}
              minLength={MIN_PASSWORD_LENGTH}
            />
          </label>

          {error && <div className="reset-password__alert reset-password__alert--error">{error}</div>}
          {success && <div className="reset-password__alert reset-password__alert--success">{success}</div>}

          <button type="submit" disabled={formDisabled}>
            {isSubmitting ? "Resetting..." : "Reset password"}
          </button>
        </form>
      </div>

      {success && (
        <div className="reset-password__modal" role="dialog" aria-live="polite" aria-modal="true">
          <div className="reset-password__modal-card">
            <h2>Password reset</h2>
            <p>{success}</p>
            <p className="reset-password__modal-note">
              Redirecting to the homepage in {redirectSeconds} seconds.
            </p>
          </div>
        </div>
      )}
    </div>
  );
}
