import { API_BASE_URL } from "./config";

let accessToken: string | null = null;
let refreshInFlight: Promise<boolean> | null = null;

function setAccessToken(token: string) {
  accessToken = token;
}

function getAccessToken(): string {
  return accessToken || "";
}

function clearAuth() {
  accessToken = null;
}

/**
 * Attempts to restore the user session by using the refresh token cookie
 * to get a new access token. Called on app initialization.
 * Note: HttpOnly cookies are automatically sent by browser, so we don't check for them explicitly.
 */
async function refreshAccessToken(): Promise<boolean> {
  if (refreshInFlight) return refreshInFlight;

  refreshInFlight = (async () => {
    try {
      const res = await fetch(`${API_BASE_URL}/auth/refresh`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
        },
        credentials: "include", // This ensures the httpOnly refresh token cookie is sent
      });

      if (!res.ok) {
        console.log("Session restore failed: refresh returned", res.status);
        return false;
      }

      const data = await res.json();
      if (data && typeof data.accessToken === "string") {
        setAccessToken(data.accessToken);
        return true;
      }

      console.log("Session restore failed: no access token in response");
      return false;
    } catch (error) {
      console.error("Failed to restore session:", error);
      return false;
    }
  })();

  const result = await refreshInFlight;
  refreshInFlight = null;
  return result;
}

async function restoreSession(): Promise<boolean> {
  return refreshAccessToken();
}

export const tokenManager = {
  setAccessToken,
  getAccessToken,
  clearAuth,
  refreshAccessToken,
  restoreSession,
};
