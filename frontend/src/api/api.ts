import { tokenManager } from "./tokenManager";
import { API_BASE_URL } from "./config";
import type { Product } from "../interfaces/ProductInterface";

async function tryRefresh(): Promise<boolean> {
  return tokenManager.refreshAccessToken();
}

function toUserFriendlyNetworkError(error: unknown): Error {
  if (error instanceof DOMException && error.name === "AbortError") {
    return new Error("Request timed out. Please try again.");
  }
  if (error instanceof TypeError) {
    return new Error("Network error. Please check your connection and try again.");
  }
  if (error instanceof Error) {
    return error;
  }
  return new Error("Network request failed. Please try again.");
}

export async function requestWithAuth(input: RequestInfo | URL, init?: RequestInit, retry = true): Promise<Response> {
  const headers = new Headers(init?.headers || {});
  const at = tokenManager.getAccessToken();
  if (at) headers.set("Authorization", `Bearer ${at}`);
  let res: Response;
  try {
    res = await fetch(input, { ...init, headers, credentials: "include" });
  } catch (error) {
    throw toUserFriendlyNetworkError(error);
  }
  if (res.status === 401 && retry) {
    const refreshed = await tryRefresh();
    if (refreshed) {
      const headers2 = new Headers(init?.headers || {});
      const at2 = tokenManager.getAccessToken();
      if (at2) headers2.set("Authorization", `Bearer ${at2}`);
      try {
        return await requestWithAuth(input, { ...init, headers: headers2, credentials: "include" }, false);
      } catch (error) {
        throw toUserFriendlyNetworkError(error);
      }
    }
  }
  return res;
}

export async function handleResponse(res: Response) {
  if (!res.ok) {
    let message = `Request failed with status ${res.status}`;
    try {
      const err = await res.json();
      // If there are field errors from validation, include them in the message
      if (err.fieldErrors && typeof err.fieldErrors === 'object') {
        const fieldMessages = Object.entries(err.fieldErrors)
          .map(([field, msg]) => `${field}: ${msg}`)
          .join('; ');
        message = fieldMessages || err.message || message;
      } else {
        message = err.message || err.error || message;
      }
    } catch {
      /* ignore */
    }
    throw new Error(message);
  }
  if (res.status === 204 || res.headers.get("Content-Length") === "0") return null;
  return res.json();
}

async function fetchJSON<T>(url: string) {
  const res = await requestWithAuth(url);
  return handleResponse(res) as Promise<T>;
}

async function postJSON<T>(url: string, data?: unknown) {
  const res = await requestWithAuth(
    url,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      body: data ? JSON.stringify(data) : undefined,
    }
  );
  return handleResponse(res) as Promise<T>;
}

async function putJSON<T>(url: string, data?: unknown) {
  const res = await requestWithAuth(
    url,
    {
      method: "PUT",
      headers: {
        "Content-Type": "application/json",
      },
      body: data ? JSON.stringify(data) : undefined,
    }
  );
  return handleResponse(res) as Promise<T>;
}


async function deleteData<T>(url: string) {
  const res = await requestWithAuth(url, { method: "DELETE" });
  return handleResponse(res) as Promise<T>;
}

function getGuestToken(): string | null {
  return localStorage.getItem("guestToken");
}

function setGuestToken(token: string) {
  localStorage.setItem("guestToken", token);
}

async function requestWithGuestToken(url: string, init?: RequestInit) {
  const headers = new Headers(init?.headers || {});
  const token = getGuestToken();
  if (token) headers.set("X-Guest-Token", token);
  return requestWithAuth(url, { ...init, headers });
}


export async function loadImageWithToken(url: string) {
  const res = await requestWithAuth(url);
  if (!res.ok) throw new Error("Failed to fetch image");
  const blob = await res.blob();
  return URL.createObjectURL(blob);
}

export const API = {
  auth: {
    register: `${API_BASE_URL}/auth/register`,
    login: `${API_BASE_URL}/auth/login`,
    logout: `${API_BASE_URL}/auth/logout`,
    refresh: `${API_BASE_URL}/auth/refresh`,
    recoverPassword: `${API_BASE_URL}/auth/recover-password`,
    twoFactorEnable: `${API_BASE_URL}/auth/2fa/enable`,
    twoFactorVerify: `${API_BASE_URL}/auth/2fa/verify`,
    twoFactorDisable: `${API_BASE_URL}/auth/2fa/disable`,
  },
  users: {
    me: `${API_BASE_URL}/users/me`,
  },
  products: {
    list: `${API_BASE_URL}/products`,
    get: (id: string) => `${API_BASE_URL}/products/${id}`,
    search: `${API_BASE_URL}/products/search`,
  },
  cart: {
    me: `${API_BASE_URL}/cart/me`,
    meItems: `${API_BASE_URL}/cart/me/items`,
    guest: `${API_BASE_URL}/cart/guest`,
    guestItems: `${API_BASE_URL}/cart/guest/items`,
  },
  orders: {
    me: `${API_BASE_URL}/orders/me`,
    detail: (id: number) => `${API_BASE_URL}/orders/me/${id}`,
    track: `${API_BASE_URL}/orders/track`,
    cancel: (id: number) => `${API_BASE_URL}/orders/me/${id}/cancel`,
  },
  checkout: {
    create: `${API_BASE_URL}/checkout`,
    reserve: `${API_BASE_URL}/checkout/reserve`,
      release: `${API_BASE_URL}/checkout/release`,
    shippingOptions: `${API_BASE_URL}/checkout/shipping-options`,
  },
  payments: {
    stripeIntent: `${API_BASE_URL}/payments/stripe/intent`,
    confirm: `${API_BASE_URL}/payments/confirm`,
  },
  categories: {
    list: `${API_BASE_URL}/categories`,
  },
  brands: {
    list: `${API_BASE_URL}/brands`,
  },
  reviews: {
    list: (productId: number) => `${API_BASE_URL}/products/${productId}/reviews`,
    create: (productId: number) => `${API_BASE_URL}/products/${productId}/reviews`,
    voteHelpfulness: (productId: number, reviewId: number) => `${API_BASE_URL}/products/${productId}/reviews/${reviewId}/helpfulness`,
    getHelpfulness: (productId: number, reviewId: number) => `${API_BASE_URL}/products/${productId}/reviews/${reviewId}/helpfulness`,
  },
};

export async function ensureGuestCart() {
  const existing = getGuestToken();
  if (!existing) {
    const created = await postJSON<{ guestToken: string }>(API.cart.guest);
    if (created?.guestToken) setGuestToken(created.guestToken);
  }
}

export type CartItemResponse = {
  id: number;
  product: { id: number; name: string; imageUrl?: string; price?: number };
  quantity: number;
  unitPrice: number;
};

export type CartResponse = {
  id: number;
  items: CartItemResponse[];
  guestToken?: string | null;
};

export type ShippingOptionResponse = {
  id: string;
  name: string;
  eta: string;
  price: number;
  currency: string;
};

export type CheckoutResponse = {
  orderId: number;
  orderNumber: string;
  orderStatus: string;
  paymentStatus: string;
  reservationExpiresAt?: string;
};

function assertCheckoutResponse(value: unknown): asserts value is CheckoutResponse {
  if (!value || typeof value !== "object") {
    throw new Error("Invalid checkout response: expected object payload");
  }

  const payload = value as Record<string, unknown>;
  const hasValidShape =
    typeof payload.orderId === "number" &&
    typeof payload.orderNumber === "string" &&
    typeof payload.orderStatus === "string" &&
    typeof payload.paymentStatus === "string";

  if (!hasValidShape) {
    throw new Error("Invalid checkout response: missing required fields");
  }
}

export type CheckoutRequest = {
  email: string;
  firstName: string;
  lastName: string;
  phone: string;
  shippingAddress: {
    line1: string;
    line2?: string;
    city: string;
    region: string;
    postalCode: string;
    country: string;
  };
  shippingOptionId: string;
  paymentProvider: "STRIPE" | "PAYPAL";
};

export type StripeIntentResponse = {
  clientSecret: string;
};

export type TwoFactorSetupResponse = {
  secret: string;
  qrDataUri: string;
  backupCodes: string[];
};

export type OrderItemResponse = {
  id?: number;
  productId?: number;
  productName: string;
  productImageUrl?: string;
  quantity: number;
  unitPrice: number;
};

export type OrderResponse = {
  id: number;
  orderNumber: string;
  status: string;
  email: string;
  firstName?: string;
  lastName?: string;
  phone?: string;
  shippingOptionName?: string;
  shippingEta?: string;
  shippingCost?: number;
  subtotal?: number;
  total: number;
  currency?: string;
  createdAt?: string;
  items?: OrderItemResponse[];
};

export type PaginatedOrderResponse = {
  content: OrderResponse[];
  page: number;
  pageSize: number;
  totalElements: number;
  totalPages: number;
  isLast: boolean;
  isFirst: boolean;
};

export async function fetchCart(isAuthenticated: boolean): Promise<CartResponse> {
  if (isAuthenticated) {
    return fetchJSON<CartResponse>(API.cart.me);
  }
  await ensureGuestCart();
  const res = await requestWithGuestToken(API.cart.guest);
  return handleResponse(res) as Promise<CartResponse>;
}

export async function addCartItem(isAuthenticated: boolean, data: { productId: number; quantity: number }) {
  if (isAuthenticated) {
    return postJSON(API.cart.meItems, data);
  }
  await ensureGuestCart();
  const res = await requestWithGuestToken(API.cart.guestItems, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(data),
  });
  return handleResponse(res);
}

export async function updateCartItem(isAuthenticated: boolean, data: { productId: number; quantity: number }): Promise<CartResponse> {
  if (isAuthenticated) {
    return putJSON<CartResponse>(API.cart.meItems, data);
  }
  await ensureGuestCart();
  const res = await requestWithGuestToken(API.cart.guestItems, {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(data),
  });
  return handleResponse(res) as Promise<CartResponse>;
}

export async function removeCartItem(isAuthenticated: boolean, productId: number): Promise<CartResponse> {
  if (isAuthenticated) {
    return deleteData<CartResponse>(`${API.cart.meItems}/${productId}`);
  }
  await ensureGuestCart();
  const res = await requestWithGuestToken(`${API.cart.guestItems}/${productId}`, {
    method: "DELETE",
  });
  return handleResponse(res) as Promise<CartResponse>;
}

export async function clearCart(isAuthenticated: boolean) {
  if (isAuthenticated) {
    return deleteData(API.cart.meItems);
  }
  await ensureGuestCart();
  const res = await requestWithGuestToken(API.cart.guestItems, { method: "DELETE" });
  return handleResponse(res);
}

export async function listShippingOptions(): Promise<ShippingOptionResponse[]> {
  return fetchJSON<ShippingOptionResponse[]>(API.checkout.shippingOptions);
}

export async function createCheckout(isAuthenticated: boolean, data: CheckoutRequest): Promise<CheckoutResponse> {
  if (isAuthenticated) {
    const response = await postJSON<CheckoutResponse>(API.checkout.create, data);
    assertCheckoutResponse(response);
    return response;
  }
  await ensureGuestCart();
  const res = await requestWithGuestToken(API.checkout.create, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(data),
  });
  const response = await (handleResponse(res) as Promise<CheckoutResponse>);
  assertCheckoutResponse(response);
  return response;
}

export async function reserveCheckout(isAuthenticated: boolean): Promise<{ expiresAt: string }> {
  if (isAuthenticated) {
    return postJSON<{ expiresAt: string }>(API.checkout.reserve, {});
  }
  await ensureGuestCart();
  const res = await requestWithGuestToken(API.checkout.reserve, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
  });
  return handleResponse(res) as Promise<{ expiresAt: string }>;
}

export async function releaseCheckoutReservation(isAuthenticated: boolean): Promise<void> {
  if (isAuthenticated) {
    return postJSON<void>(API.checkout.release, {});
  }
  await ensureGuestCart();
  const res = await requestWithGuestToken(API.checkout.release, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
  });
  return handleResponse(res) as Promise<void>;
}

export async function createStripeIntent(orderId: number): Promise<StripeIntentResponse> {
  return postJSON<StripeIntentResponse>(API.payments.stripeIntent, { orderId });
}

export async function confirmPayment(data: {
  orderId: number;
  provider: "STRIPE" | "PAYPAL";
  status: "SUCCESS" | "FAILURE" | "PENDING" | "REFUNDED";
  failureReason?: string;
}) {
  return postJSON(API.payments.confirm, data);
}

export async function fetchOrderDetail(orderId: number) {
  return fetchJSON(API.orders.detail(orderId));
}

export async function fetchOrders(options?: {
  status?: string;
  from?: string;
  to?: string;
  page?: number;
  size?: number;
  sort?: string;
}): Promise<PaginatedOrderResponse> {
  const searchParams = new URLSearchParams();
  if (options?.status) searchParams.append('status', options.status);
  if (options?.from) searchParams.append('from', options.from);
  if (options?.to) searchParams.append('to', options.to);
  if (options?.page !== undefined) searchParams.append('page', options.page.toString());
  if (options?.size !== undefined) searchParams.append('size', options.size.toString());
  if (options?.sort) searchParams.append('sort', options.sort);

  const url = `${API.orders.me}${searchParams.toString() ? '?' + searchParams.toString() : ''}`;
  return fetchJSON<PaginatedOrderResponse>(url);
}

export async function trackOrder(orderNumber: string, email: string) {
  const url = `${API.orders.track}?orderNumber=${orderNumber}&email=${encodeURIComponent(email)}`;
  return fetchJSON(url);
}

export async function cancelOrder(orderId: number): Promise<OrderResponse> {
  return postJSON<OrderResponse>(API.orders.cancel(orderId));
}

export async function fetchUserData() {
  const user = await fetchJSON<{
    id?: number;
    firstName: string;
    lastName: string;
    email: string;
    phone?: string;
    roles?: string[];
    twoFactorEnabled?: boolean;
    adminTwoFactorRequired?: boolean;
    oauthUser?: boolean;
    oauthProvider?: string;
  }>(API.users.me);
  // User data is now managed by AuthContext, not localStorage
  return user;
}

export async function enableTwoFactorAuth(): Promise<TwoFactorSetupResponse> {
  return postJSON<TwoFactorSetupResponse>(API.auth.twoFactorEnable, {});
}

export async function verifyTwoFactorAuth(code: string) {
  const data = await postJSON<{ accessToken: string; expiresIn?: number }>(API.auth.twoFactorVerify, { code });
  if (data?.accessToken) {
    tokenManager.setAccessToken(data.accessToken);
  }
  return data;
}

export async function disableTwoFactorAuth(): Promise<void> {
  await postJSON<void>(API.auth.twoFactorDisable, {});
}

export type LoginUserResponse = {
  accessToken?: string;
  refreshToken?: string;
  expiresIn?: number;
  requiresTwoFactor?: boolean;
  user?: {
    id?: number;
    firstName: string;
    lastName: string;
    email: string;
    phone?: string;
    roles?: string[];
    twoFactorEnabled?: boolean;
    adminTwoFactorRequired?: boolean;
    oauthUser?: boolean;
    oauthProvider?: string;
  };
};

export async function loginUser(email: string, password: string, totpCode?: string): Promise<LoginUserResponse> {
  const payload: { email: string; password: string; totpCode?: string } = { email, password };
  if (totpCode) {
    payload.totpCode = totpCode;
  }

  const data = await postJSON<{
    accessToken?: string;
    refreshToken?: string;
    expiresIn?: number;
    requiresTwoFactor?: boolean;
  }>(API.auth.login, payload);

  if (data.requiresTwoFactor) {
    return { requiresTwoFactor: true };
  }

  if (!data.accessToken) {
    throw new Error("Login failed: missing access token");
  }

  tokenManager.setAccessToken(data.accessToken);
  const userData = await fetchUserData();
  return { ...data, user: userData };
}

export async function registerUser(userData: {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  phone?: string;
  captchaToken?: string;
}) {
  // Map captchaToken to recaptchaToken for backend compatibility
  const { captchaToken, ...basePayload } = userData;
  const payload = {
    ...basePayload,
    recaptchaToken: captchaToken,
  };

  const data = await postJSON<{ accessToken: string; refreshToken?: string; expiresIn?: number }>(
    API.auth.register,
    payload
  );
  tokenManager.setAccessToken(data.accessToken);
  const userDataResponse = await fetchUserData();
  return { ...data, user: userDataResponse };
}

export async function logoutUser() {
  try {
    await postJSON(API.auth.logout);
  } catch {
    // ignore
  } finally {
    tokenManager.clearAuth();
  }
}

export async function requestPasswordReset(email: string): Promise<void> {
  await postJSON<void>(API.auth.recoverPassword, { email });
}

export async function fetchCategories(): Promise<Array<{ id: number; name: string; recommendedCategoryId?: number | null }>> {
  return fetchJSON<Array<{ id: number; name: string; recommendedCategoryId?: number | null }>>(API.categories.list);
}

export async function fetchBrands(): Promise<Array<{ id: number; name: string }>> {
  return fetchJSON<Array<{ id: number; name: string }>>(API.brands.list);
}

export async function searchProducts(params: {
  name?: string;
  minPrice?: number;
  maxPrice?: number;
  brandIds?: number[];
  categoryIds?: number[];
  page?: number;
  size?: number;
  sortBy?: string;
}): Promise<{ content: Product[]; totalPages: number; totalElements: number; currentPage: number }> {
  const searchParams = new URLSearchParams();
  if (params.name) searchParams.append('name', params.name);
  if (params.minPrice !== undefined) searchParams.append('minPrice', params.minPrice.toString());
  if (params.maxPrice !== undefined) searchParams.append('maxPrice', params.maxPrice.toString());
  if (params.brandIds?.length) params.brandIds.forEach(id => searchParams.append('brandIds', id.toString()));
  if (params.categoryIds?.length) params.categoryIds.forEach(id => searchParams.append('categoryIds', id.toString()));
  if (params.page !== undefined) searchParams.append('page', params.page.toString());
  if (params.size !== undefined) searchParams.append('size', params.size.toString());
  if (params.sortBy) searchParams.append('sortBy', params.sortBy);

  const url = `${API.products.search}?${searchParams.toString()}`;
  const raw = await fetchJSON<unknown>(url);

  const toFiniteNumber = (value: unknown): number | undefined => {
    if (typeof value === 'number' && Number.isFinite(value)) {
      return value;
    }
    if (typeof value === 'string') {
      const parsed = Number(value);
      if (Number.isFinite(parsed)) {
        return parsed;
      }
    }
    return undefined;
  };

  if (Array.isArray(raw)) {
    return {
      content: raw as Product[],
      totalElements: raw.length,
      totalPages: raw.length > 0 ? 1 : 0,
      currentPage: 0,
    };
  }

  const payload = (raw ?? {}) as Record<string, unknown>;
  const nestedPage =
    payload.page && typeof payload.page === 'object'
      ? (payload.page as Record<string, unknown>)
      : null;

  const content = Array.isArray(payload.content) ? (payload.content as Product[]) : [];

  const totalElements =
    toFiniteNumber(payload.totalElements) ??
    toFiniteNumber(nestedPage?.totalElements) ??
    content.length;

  const inferredPageSize = params.size ?? (content.length > 0 ? content.length : 1);
  const totalPages =
    toFiniteNumber(payload.totalPages) ??
    toFiniteNumber(nestedPage?.totalPages) ??
    (totalElements > 0 ? Math.ceil(totalElements / inferredPageSize) : 0);

  const currentPage =
    toFiniteNumber(payload.currentPage) ??
    toFiniteNumber(payload.number) ??
    toFiniteNumber(nestedPage?.number) ??
    (params.page ?? 0);

  return {
    content,
    totalElements,
    totalPages,
    currentPage,
  };
}

export async function fetchReviews(productId: number, sortBy?: string): Promise<Array<{
  id: number;
  userId: number;
  userName: string;
  rating: number;
  comment: string;
  createdAt: string;
  helpfulCount: number;
  notHelpfulCount: number;
  userVote: boolean | null;
}>> {
  const url = sortBy 
    ? `${API.reviews.list(productId)}?sortBy=${sortBy}`
    : API.reviews.list(productId);
  return fetchJSON(url);
}

export async function postReview(productId: number, reviewData: {
  rating: number;
  comment: string;
}): Promise<unknown> {
  return postJSON(API.reviews.create(productId), reviewData);
}

export async function voteOnReviewHelpfulness(
  productId: number,
  reviewId: number,
  isHelpful: boolean
): Promise<{
  reviewId: number;
  helpfulCount: number;
  notHelpfulCount: number;
  userVote: boolean;
}> {
  return postJSON(API.reviews.voteHelpfulness(productId, reviewId), { isHelpful });
}

export async function getReviewHelpfulness(
  productId: number,
  reviewId: number
): Promise<{
  reviewId: number;
  helpfulCount: number;
  notHelpfulCount: number;
  userVote: boolean | null;
}> {
  return fetchJSON(API.reviews.getHelpfulness(productId, reviewId));
}

// Contact Message API

export type ContactMessageRequest = {
  firstName: string;
  lastName: string;
  email: string;
  queryType: string;
  message: string;
};

export type ContactMessageResponse = {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  queryType: string;
  message: string;
  userId: number | null;
  submittedAt: string;
};

export async function submitContactMessage(data: ContactMessageRequest): Promise<ContactMessageResponse> {
  const res = await requestWithAuth(`${API_BASE_URL}/contact`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(data),
  });
  return handleResponse(res);
}