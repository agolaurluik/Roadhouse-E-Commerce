export interface ImageUrls {
  thumbnail: string;
  medium: string;
  large: string;
}

export interface Product {
  id: number;
  name: string;
  description: string;
  price: number;
  salePrice?: number;
  stockQuantity: number;
  brandId: number;
  categoryId: number;
  imageUrl: string;  // Legacy field
  images?: ImageUrls; // New multi-size images
  weight: number;
  dimensions: string;
  specs?: string;
  rating?: number;
  averageRating?: number;
  ratingCount?: number;
  createdAt?: string;
}