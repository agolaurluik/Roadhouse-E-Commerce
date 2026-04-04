import { useEffect, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { fetchUserData } from "../api/api";
import { tokenManager } from "../api/tokenManager";

export function OAuthCallback() {
  const location = useLocation();
  const navigate = useNavigate();
  const [message, setMessage] = useState("Finishing sign-in...");

  useEffect(() => {
    const params = new URLSearchParams(location.search);
    const accessToken = params.get("accessToken");
    const expiresIn = params.get("expiresIn");

    if (!accessToken) {
      setMessage("Missing access token from OAuth provider.");
      return;
    }

    // Persist tokens (access in memory). Refresh token is set by backend as HttpOnly cookie.
    tokenManager.setAccessToken(accessToken);
    void expiresIn;

    // Fetch profile to populate header
    fetchUserData()
      .then(() => {
        setMessage("Signed in. Redirecting...");
        setTimeout(() => navigate("/"), 500);
      })
      .catch(() => {
        setMessage("Signed in, but failed to load profile.");
        setTimeout(() => navigate("/"), 1000);
      });
  }, [location.search, navigate]);

  return (
    <div style={{ display: "flex", alignItems: "center", justifyContent: "center", minHeight: "60vh" }}>
      <p>{message}</p>
    </div>
  );
}
