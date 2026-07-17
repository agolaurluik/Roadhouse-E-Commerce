import JSZip from 'jszip';
import { API_BASE_URL } from './config';
import { requestWithAuth, handleResponse } from './api';

export type AdminProduct = {
  id: number;
  name: string;
  description?: string;
  price: number;
  stockQuantity: number;
  brandId: number;
  categoryId: number;
  imageUrl?: string;
  salePrice?: number;
  weight?: number;
  dimensions?: string;
  specs?: string;
};

export type AdminProductPayload = {
  name: string;
  description?: string;
  price: number;
  stockQuantity: number;
  brandId: number;
  categoryId: number;
  imageUrl?: string;
  salePrice?: number;
  weight?: number;
  dimensions?: string;
  specs?: string;
};

type BulkProductInput = AdminProductPayload & {
  imageName?: string;
};

export type CategoryItem = {
  id: number;
  name: string;
  recommendedCategoryId?: number | null;
};

export type CategoryPayload = {
  name: string;
  recommendedCategoryId?: number | null;
};
export type BrandItem = { id: number; name: string };

export type AdminOrder = {
  id: number;
  orderNumber?: string;
  status: string;
  email?: string;
  firstName?: string;
  lastName?: string;
  phone?: string;
  shippingOptionName?: string;
  subtotal?: number;
  shippingCost?: number;
  total?: number;
  currency?: string;
  createdAt?: string;
  items?: Array<{
    id: number;
    productId: number;
    productName: string;
    productImageUrl?: string;
    quantity: number;
    unitPrice: number;
  }>;
};

export type PaginatedOrdersResponse = {
  content: AdminOrder[];
  page: number;
  pageSize: number;
  totalElements: number;
  totalPages: number;
  isLast: boolean;
  isFirst: boolean;
};

export type OrderSearchParams = {
  search?: string;
  status?: string;
  page?: number;
  size?: number;
  sort?: string;
};

export type ProductSearchPageResponse = {
  content: AdminProduct[];
  totalPages: number;
  totalElements: number;
  page: number;
  isLast: boolean;
};

export type ProductSearchParams = {
  page?: number;
  size?: number;
  name?: string;
  brandId?: string;
  categoryId?: string;
  sortField?: 'name' | 'price' | 'stockQuantity' | 'id';
  sortDirection?: 'asc' | 'desc';
};

export type AdminRefund = {
  id: number;
  orderId: number;
  orderNumber: string;
  paymentTransactionId: string;
  amount: number;
  currency: string;
  type: string;
  method: string;
  status: string;
  reason?: string;
  createdBy?: string;
  createdAt?: string;
  updatedAt?: string;
};

export type DeliveryOption = {
  id: string;
  name: string;
  eta: string;
  price: number;
  currency: string;
};

export type AdminUser = {
  id: number;
  firstName?: string;
  lastName?: string;
  email: string;
  phone?: string;
  roles?: string[];
  createdAt?: string;
};

async function requestJSON<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await requestWithAuth(`${API_BASE_URL}${path}`, init);
  return handleResponse(res) as Promise<T>;
}

async function requestFirstAvailable<T>(requests: Array<() => Promise<T>>): Promise<T> {
  let lastError: unknown = null;

  for (const request of requests) {
    try {
      return await request();
    } catch (error) {
      lastError = error;
    }
  }

  throw lastError instanceof Error ? lastError : new Error('All endpoint attempts failed');
}

function parseCsvLine(line: string): string[] {
  const values: string[] = [];
  let current = '';
  let inQuotes = false;

  for (let i = 0; i < line.length; i++) {
    const char = line[i];

    if (char === '"') {
      if (inQuotes && line[i + 1] === '"') {
        // Escaped quote ("") -> single quote (")
        current += '"';
        i++; // Skip next quote
      } else {
        // Toggle quote state
        inQuotes = !inQuotes;
      }
    } else if (char === ',' && !inQuotes) {
      // Unquoted comma is field delimiter
      values.push(current.trim());
      current = '';
    } else {
      current += char;
    }
  }
  values.push(current.trim());
  return values;
}

function parseCsv(text: string): BulkProductInput[] {
  const lines = text.split(/\r?\n/).map((line) => line.trim()).filter(Boolean);
  if (!lines.length) return [];

  const headers = parseCsvLine(lines[0]);
  return lines.slice(1).map((line) => {
    const values = parseCsvLine(line);
    const row = headers.reduce<Record<string, string>>((acc, header, index) => {
      const val = values[index] || '';
      // If the value looks like JSON, parse it; otherwise keep as string
      if (val.startsWith('{') && val.endsWith('}')) {
        try {
          acc[header] = JSON.stringify(JSON.parse(val)); // Re-stringify to normalize
        } catch {
          acc[header] = val; // Keep as-is if not valid JSON
        }
      } else {
        acc[header] = val;
      }
      return acc;
    }, {});

    return {
      name: row.name,
      description: row.description || undefined,
      price: Number(row.price || 0),
      stockQuantity: Number(row.stockQuantity || 0),
      brandId: Number(row.brandId || 0),
      categoryId: Number(row.categoryId || 0),
      imageUrl: row.imageUrl || undefined,
      imageName: row.imageName || row.image || undefined,
      salePrice: row.salePrice ? Number(row.salePrice) : undefined,
      weight: row.weight ? Number(row.weight) : undefined,
      dimensions: row.dimensions || undefined,
      specs: row.specs || undefined,
    };
  });
}

async function parseBulkUploadFile(file: File): Promise<BulkProductInput[]> {
  const text = await file.text();
  const fileName = file.name.toLowerCase();

  try {
    if (fileName.endsWith('.json')) {
      const parsed = JSON.parse(text);
      if (!Array.isArray(parsed)) {
        throw new Error('JSON upload must be an array of product objects');
      }
      return (parsed as BulkProductInput[]).map((item) => ({
        ...item,
        specs: item.specs ? (typeof item.specs === 'string' ? item.specs : JSON.stringify(item.specs)) : undefined,
        imageName: item.imageName || (item as { image?: string }).image,
      }));
    }

    if (fileName.endsWith('.csv')) {
      return parseCsv(text);
    }

    throw new Error('Unsupported file type. Use .json or .csv');
  } catch (error: unknown) {
    const message = error instanceof Error ? error.message : String(error);
    if (fileName.endsWith('.json')) {
      throw new Error(`Failed to parse JSON file: ${message}`);
    }
    if (fileName.endsWith('.csv')) {
      throw new Error(`Failed to parse CSV file: ${message}`);
    }
    throw error;
  }
}

export async function listProducts(): Promise<AdminProduct[]> {
  const pageSize = 100;
  let page = 0;
  let totalPages = 1;
  const allProducts: AdminProduct[] = [];

  while (page < totalPages) {
    const params = new URLSearchParams();
    params.set('page', String(page));
    params.set('size', String(pageSize));

    const response = await requestJSON<ProductSearchPageResponse>(`/products/search?${params.toString()}`);
    allProducts.push(...response.content);
    totalPages = Math.max(response.totalPages ?? 1, 1);
    page += 1;
  }

  return allProducts;
}

export async function listProductsPaginated(params: ProductSearchParams): Promise<ProductSearchPageResponse> {
  const search = new URLSearchParams();

  search.set('page', String(params.page ?? 0));
  search.set('size', String(params.size ?? 25));

  if (params.name?.trim()) {
    search.set('name', params.name.trim());
  }

  if (params.brandId) {
    search.append('brandIds', params.brandId);
  }

  if (params.categoryId) {
    search.append('categoryIds', params.categoryId);
  }

  const sortField = params.sortField ?? 'id';
  const sortDirection = params.sortDirection ?? 'desc';
  search.set('sort', `${sortField},${sortDirection}`);

  const raw = await requestJSON<Record<string, unknown>>(`/products/search?${search.toString()}`);

  const content = Array.isArray(raw.content) ? (raw.content as AdminProduct[]) : [];

  const pageObj = (raw.page && typeof raw.page === 'object')
    ? (raw.page as Record<string, unknown>)
    : null;

  const readNumber = (...values: unknown[]): number | null => {
    for (const value of values) {
      const n = Number(value);
      if (Number.isFinite(n)) return n;
    }
    return null;
  };

  const parsedTotalElements = readNumber(
    raw.totalElements,
    raw.total_items,
    raw.totalItems,
    pageObj?.totalElements,
    pageObj?.total_items,
    pageObj?.totalItems,
  );

  const parsedTotalPages = readNumber(
    raw.totalPages,
    raw.total_pages,
    pageObj?.totalPages,
    pageObj?.total_pages,
  );

  const parsedPage = readNumber(
    raw.number,
    raw.page,
    raw.pageNumber,
    pageObj?.number,
    pageObj?.pageNumber,
    pageObj?.index,
    params.page,
    0,
  ) ?? 0;

  const explicitIsLast = typeof raw.last === 'boolean'
    ? raw.last
    : (typeof pageObj?.last === 'boolean' ? pageObj.last : null);

  const totalElements = parsedTotalElements ?? content.length;
  const totalPages = parsedTotalPages ?? Math.ceil(totalElements / (params.size ?? 25));
  const isLast = explicitIsLast ?? (parsedPage >= Math.max(totalPages - 1, 0));

  return {
    content,
    totalElements,
    totalPages,
    page: Number.isFinite(parsedPage) ? parsedPage : 0,
    isLast,
  };
}

export async function createProduct(payload: AdminProductPayload): Promise<AdminProduct> {
  return requestJSON<AdminProduct>('/products', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });
}

export async function updateProduct(id: number, payload: AdminProductPayload): Promise<AdminProduct> {
  return requestJSON<AdminProduct>(`/products/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });
}

export async function deleteProduct(id: number): Promise<void> {
  await requestJSON<void>(`/products/${id}`, { method: 'DELETE' });
}

export async function bulkUploadProducts(file: File): Promise<AdminProduct[]> {
  const payload = await parseBulkUploadFile(file);
  const cleanPayload: AdminProductPayload[] = payload.map(({ imageName, ...product }) => ({
    ...product,
    specs: product.specs ? (typeof product.specs === 'string' ? product.specs : JSON.stringify(product.specs)) : undefined,
  }));
  return requestJSON<AdminProduct[]>('/products/bulk', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(cleanPayload),
  });
}

export async function bulkUploadProductsFromJson(jsonFile: File): Promise<{ createdCount: number; failedCount: number; errors: { productName: string; error: string }[] }> {
  const products = await parseBulkUploadFile(jsonFile);
  const results = {
    createdCount: 0,
    failedCount: 0,
    errors: [] as { productName: string; error: string }[],
  };

  for (const product of products) {
    try {
      const { imageName, ...payload } = product;
      // Ensure specs is a JSON string if it's an object
      const finalPayload: AdminProductPayload = {
        ...payload,
        specs: payload.specs ? (typeof payload.specs === 'string' ? payload.specs : JSON.stringify(payload.specs)) : undefined,
      };
      await createProduct(finalPayload);
      results.createdCount++;
    } catch (error) {
      const errorMessage = error instanceof Error ? error.message : String(error);
      results.errors.push({
        productName: product.name || 'Unknown',
        error: errorMessage,
      });
      results.failedCount++;
    }
  }

  return results;
}

async function createProductWithImage(payload: AdminProductPayload, image?: File): Promise<AdminProduct> {
  const formData = new FormData();
  formData.append('product', new Blob([JSON.stringify(payload)], { type: 'application/json' }));
  if (image) {
    formData.append('image', image, image.name);
  }

  const res = await requestWithAuth(`${API_BASE_URL}/products`, {
    method: 'POST',
    body: formData,
  });

  return handleResponse(res) as Promise<AdminProduct>;
}

function normalizeFileName(path: string): string {
  return path.split('/').pop()?.split('\\').pop()?.toLowerCase() || path.toLowerCase();
}

async function extractImagesFromZip(zipFile: File): Promise<Map<string, File>> {
  const zip = await JSZip.loadAsync(zipFile);
  const imageMap = new Map<string, File>();

  const entries = Object.values(zip.files).filter((entry) => !entry.dir);

  for (const entry of entries) {
    const lower = entry.name.toLowerCase();
    const isImage = ['.png', '.jpg', '.jpeg', '.webp', '.gif'].some((ext) => lower.endsWith(ext));
    if (!isImage) continue;

    const blob = await entry.async('blob');
    const name = normalizeFileName(entry.name);
    
    // Determine MIME type based on file extension
    let mimeType = blob.type || 'application/octet-stream';
    if (lower.endsWith('.png')) {
      mimeType = 'image/png';
    } else if (lower.endsWith('.jpg') || lower.endsWith('.jpeg')) {
      mimeType = 'image/jpeg';
    } else if (lower.endsWith('.webp')) {
      mimeType = 'image/webp';
    } else if (lower.endsWith('.gif')) {
      mimeType = 'image/gif';
    }
    
    const file = new File([blob], name, { type: mimeType });
    imageMap.set(name, file);
  }

  return imageMap;
}

export async function bulkUploadProductsWithImages(dataFile: File, imagesZipFile: File): Promise<{ createdCount: number; missingImages: string[] }> {
  const products = await parseBulkUploadFile(dataFile);
  const images = await extractImagesFromZip(imagesZipFile);

  const missingImages: string[] = [];
  let createdCount = 0;

  for (const productInput of products) {
    const { imageName, ...product } = productInput;
    const normalizedImageName = imageName ? normalizeFileName(imageName) : '';
    const imageFile = normalizedImageName ? images.get(normalizedImageName) : undefined;

    if (imageName && !imageFile) {
      missingImages.push(imageName);
    }

    await createProductWithImage(product, imageFile);
    createdCount += 1;
  }

  return { createdCount, missingImages };
}

export async function listCategories(): Promise<CategoryItem[]> {
  return requestJSON<CategoryItem[]>('/categories');
}

export async function createCategory(payload: CategoryPayload): Promise<CategoryItem> {
  return requestJSON<CategoryItem>('/categories', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      name: payload.name,
      recommendedCategoryId: payload.recommendedCategoryId ?? null,
    }),
  });
}

export async function updateCategory(id: number, payload: CategoryPayload): Promise<CategoryItem> {
  return requestJSON<CategoryItem>(`/categories/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      name: payload.name,
      recommendedCategoryId: payload.recommendedCategoryId ?? null,
    }),
  });
}

export async function deleteCategory(id: number): Promise<void> {
  await requestJSON<void>(`/categories/${id}`, { method: 'DELETE' });
}

export async function listBrands(): Promise<BrandItem[]> {
  return requestJSON<BrandItem[]>('/brands');
}

export async function createBrand(name: string): Promise<BrandItem> {
  return requestJSON<BrandItem>('/brands', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ name }),
  });
}

export async function updateBrand(id: number, name: string): Promise<BrandItem> {
  return requestJSON<BrandItem>(`/brands/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ name }),
  });
}

export async function deleteBrand(id: number): Promise<void> {
  await requestJSON<void>(`/brands/${id}`, { method: 'DELETE' });
}

export async function listAllOrders(params: OrderSearchParams = {}): Promise<PaginatedOrdersResponse> {
  const query = new URLSearchParams();
  if (params.search) query.set('search', params.search);
  if (params.status) query.set('status', params.status);
  query.set('page', String(params.page ?? 0));
  query.set('size', String(params.size ?? 20));
  if (params.sort) query.set('sort', params.sort);

  const qs = query.toString();
  return requestJSON<PaginatedOrdersResponse>(`/orders/admin?${qs}`);
}

export async function updateOrderStatus(orderId: number, status: string): Promise<AdminOrder> {
  return requestFirstAvailable<AdminOrder>([
    () => requestJSON<AdminOrder>(`/orders/${orderId}/status`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ status }),
    }),
    () => requestJSON<AdminOrder>(`/admin/orders/${orderId}/status`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ status }),
    }),
  ]);
}

export async function listRefunds(): Promise<AdminRefund[]> {
  return requestJSON<AdminRefund[]>('/payments/refunds');
}

export async function updateRefundStatus(refundId: number, status: string): Promise<AdminRefund> {
  return requestFirstAvailable<AdminRefund>([
    () => requestJSON<AdminRefund>(`/refunds/${refundId}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ status }),
    }),
    () => requestJSON<AdminRefund>(`/admin/refunds/${refundId}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ status }),
    }),
  ]);
}

export async function listDeliveryOptions(): Promise<DeliveryOption[]> {
  return requestFirstAvailable<DeliveryOption[]>([
    () => requestJSON<DeliveryOption[]>('/admin/delivery-options'),
    () => requestJSON<DeliveryOption[]>('/checkout/shipping-options'),
  ]);
}

export async function saveDeliveryOption(option: DeliveryOption): Promise<DeliveryOption> {
  return requestFirstAvailable<DeliveryOption>([
    () => requestJSON<DeliveryOption>(`/checkout/shipping-options/${option.id}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(option),
    }),
    () => requestJSON<DeliveryOption>('/admin/delivery-options', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(option),
    }),
  ]);
}

export async function createDeliveryOption(option: DeliveryOption): Promise<DeliveryOption> {
  return requestFirstAvailable<DeliveryOption>([
    () => requestJSON<DeliveryOption>('/admin/delivery-options', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(option),
    }),
    () => requestJSON<DeliveryOption>(`/checkout/shipping-options/${option.id}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(option),
    }),
  ]);
}

export async function deleteDeliveryOption(id: string): Promise<void> {
  await requestFirstAvailable<void>([
    () => requestJSON<void>(`/admin/delivery-options/${id}`, {
      method: 'DELETE',
    }),
    () => requestJSON<void>(`/checkout/shipping-options/${id}`, {
      method: 'DELETE',
    }),
  ]);
}

export type PaginatedUsers = {
  content: AdminUser[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};

export async function listUsers(): Promise<AdminUser[]> {
  return requestFirstAvailable<AdminUser[]>([
    () => requestJSON<AdminUser[]>('/users'),
    () => requestJSON<AdminUser[]>('/admin/users'),
  ]);
}

export async function listUsersPaginated(
  page = 0,
  size = 20,
  search = '',
  sortBy = 'id',
  sortDir = 'asc',
): Promise<PaginatedUsers> {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
    search,
    sortBy,
    sortDir,
  });
  return requestJSON<PaginatedUsers>(`/admin/users?${params.toString()}`);
}

export async function updateUserRoles(userId: number, roles: string[]): Promise<AdminUser> {
  return requestFirstAvailable<AdminUser>([
    () => requestJSON<AdminUser>(`/users/${userId}/roles`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ roles }),
    }),
    () => requestJSON<AdminUser>(`/admin/users/${userId}/roles`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ roles }),
    }),
  ]);
}

export type ReservationDebugInfo = {
  reservationId: number;
  productId: number;
  productName: string;
  quantity: number;
  status: string;
  cartIdentifier?: string;
  orderId?: number;
  reservedAt: string;
  expiresAt: string;
};

export type ProductReservationSummary = {
  productId: number;
  productName: string;
  totalStock: number;
  activeReservations: number;
  availableStock: number;
  reservations: ReservationDebugInfo[];
};

export async function listActiveReservations(): Promise<ProductReservationSummary[]> {
  return requestJSON<ProductReservationSummary[]>('/admin/reservations');
}

export async function getProductReservations(productId: number): Promise<ProductReservationSummary> {
  return requestJSON<ProductReservationSummary>(`/admin/reservations/product/${productId}`);
}

export type ManualRefundItem = {
  orderItemId: number;
  quantity: number;
};

export type ManualRefundRequest = {
  type: 'FULL' | 'PARTIAL';
  items?: ManualRefundItem[];
};

export type ManualRefundResponse = {
  orderId: number;
  type: string;
  refundAmount: number;
  currency: string;
  status: string;
  message: string;
};

export async function processManualRefund(orderId: number, request: ManualRefundRequest): Promise<ManualRefundResponse> {
  return requestJSON<ManualRefundResponse>(`/orders/${orderId}/refund/manual`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
  });
}

// Review Admin API

export type FlaggedReview = {
  id: number;
  productId: number;
  userId: number;
  userName: string;
  rating: number;
  comment: string;
  createdAt: string;
  updatedAt: string;
  helpfulCount: number;
  notHelpfulCount: number;
  userVote: boolean | null;
};

export async function getFlaggedReviews(): Promise<FlaggedReview[]> {
  return requestJSON<FlaggedReview[]>('/admin/reviews/flagged');
}

export async function deleteReview(reviewId: number): Promise<void> {
  return requestJSON<void>(`/admin/reviews/${reviewId}`, {
    method: 'DELETE',
  });
}

// Contact Message Admin API

export type ContactMessage = {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  queryType: string;
  message: string;
  userId: number | null;
  submittedAt: string;
  isRead: boolean;
  isResolved: boolean;
  resolvedAt: string | null;
  adminNotes: string | null;
};

export type ContactMessagesResponse = {
  messages: ContactMessage[];
  currentPage: number;
  totalPages: number;
  totalItems: number;
};

export type UpdateContactMessageRequest = {
  isRead?: boolean;
  isResolved?: boolean;
  adminNotes?: string;
};

export async function getContactMessages(
  page: number = 0,
  size: number = 20,
  search: string = '',
  sortBy: string = 'submittedAt',
  sortDir: string = 'desc'
): Promise<ContactMessagesResponse> {
  const params = new URLSearchParams({
    page: page.toString(),
    size: size.toString(),
    search,
    sortBy,
    sortDir,
  });
  return requestJSON<ContactMessagesResponse>(`/admin/contact-messages?${params}`);
}

export async function getContactMessageById(id: number): Promise<ContactMessage> {
  return requestJSON<ContactMessage>(`/admin/contact-messages/${id}`);
}

export async function updateContactMessage(
  id: number,
  request: UpdateContactMessageRequest
): Promise<ContactMessage> {
  return requestJSON<ContactMessage>(`/admin/contact-messages/${id}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
  });
}

export async function deleteContactMessage(id: number): Promise<void> {
  return requestJSON<void>(`/admin/contact-messages/${id}`, {
    method: 'DELETE',
  });
}

export async function getUnreadContactCount(): Promise<{ count: number }> {
  return requestJSON<{ count: number }>('/admin/contact-messages/unread-count');
}