const rawBackendBaseUrl = import.meta.env.VITE_BACKEND_BASE_URL
const rawApiBaseUrl = import.meta.env.VITE_API_BASE_URL

export const BACKEND_BASE_URL = (rawBackendBaseUrl ?? 'http://localhost:8080').replace(/\/$/, '')
export const API_BASE_URL = (rawApiBaseUrl ?? `${BACKEND_BASE_URL}/api`).replace(/\/$/, '')
