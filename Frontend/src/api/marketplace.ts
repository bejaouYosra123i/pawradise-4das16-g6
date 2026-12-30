import { del, get, post, put } from './http';

const root = '/marketplace/api';

export type TargetAnimal = 'DOG' | 'CAT' | 'BIRD' | 'FISH' | 'RODENT' | 'OTHER';
export type SellerStatus = 'PENDING' | 'ACTIVE' | 'SUSPENDED';
export type OrderStatus = 'PENDING' | 'PAID' | 'SHIPPED' | 'DELIVERED' | 'CANCELLED' | 'REFUNDED';
export type PaymentStatus = 'PENDING' | 'SUCCESS' | 'FAILED' | 'REFUNDED';
export type PaymentMethod = 'CARD_TEST' | 'CASH_ON_DELIVERY';
export type DeliveryStatus = 'PREPARING' | 'SHIPPED' | 'DELIVERED' | 'RETURNED';
export type DeliveryPriority = 'NORMAL' | 'EXPRESS';

export type Product = {
  id: number;
  name: string;
  description: string | null;
  price: number | string;
  imageUrl: string | null;
  targetAnimal: TargetAnimal | null;
  stockQuantity: number;
  available: boolean;
  lowStock: boolean;
  sellerId: number;
  shopName: string | null;
  categoryId: number;
  categoryName: string | null;
};

export type ProductInput = {
  name: string;
  description: string;
  price: number;
  imageUrl: string;
  targetAnimal: TargetAnimal | null;
  stockQuantity: number;
  lowStockThreshold: number;
  sellerId: number;
  categoryId: number;
};

export type Category = { id: number; name: string; description: string | null };
export type Seller = { id: number; userId: string; shopName: string; email: string; status: SellerStatus };
export type CartItem = { id: number; productId: number; productName: string; unitPrice: number | string; quantity: number; subtotal: number | string };
export type Cart = { id: number; userId: string; status: string; items: CartItem[]; total: number | string };
export type OrderItem = { productId: number; productName: string; sellerId: number; unitPrice: number | string; quantity: number; subtotal: number | string };
export type Order = {
  id: number;
  userId: string;
  status: OrderStatus;
  orderType: string;
  discountAmount: number | string;
  totalAmount: number | string;
  shippingAddress: string;
  createdAt: string;
  items: OrderItem[];
  paymentStatus: PaymentStatus | null;
  trackingNumber: string | null;
  adoptionId: number | null;
  campaignId: string | null;
  rescueMissionId: number | null;
};
export type SellerOrder = { orderId: number; status: OrderStatus; createdAt: string; grossAmount: number | string; items: OrderItem[] };
export type Payment = { id: number; orderId: number; method: PaymentMethod; status: PaymentStatus; amount: number | string; paidAt: string | null };
export type Delivery = { id: number; orderId: number; status: DeliveryStatus; priority: DeliveryPriority; trackingNumber: string; address: string };
export type Coupon = { id: number; code: string; userId: string; candidatureId: string | null; discountPercent: number; used: boolean; expiresAt: string | null; createdAt: string | null };
export type SellerNotification = { id: number; sellerId: number; productId: number; productName: string; currentStock: number; threshold: number; suggestedRestockQty: number; message: string | null; read: boolean; createdAt: string | null };
export type ProductRecommendation = { product: Product; score: number; reasons: string[] };
export type AnimalRecommendation = {
  animalId: number;
  detectedSpecies: TargetAnimal | null;
  allergies: string | null;
  vaccinationUpToDate: boolean;
  overdueVaccines: string[];
  recommendations: ProductRecommendation[];
};

function query(params: Record<string, string | number | undefined | null>) {
  const search = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') search.set(key, String(value));
  });
  const text = search.toString();
  return text ? `?${text}` : '';
}

export const marketplaceApi = {
  products: (filters: { categoryId?: number; sellerId?: number; targetAnimal?: string; search?: string }) =>
    get<Product[]>(`${root}/products${query(filters)}`),
  product: (id: number) => get<Product>(`${root}/products/${id}`),
  recommendations: (animalId: number, targetAnimal?: string) =>
    get<AnimalRecommendation>(`${root}/products/recommendations/${animalId}${query({ targetAnimal })}`),
  createProduct: (body: ProductInput) => post<Product>(`${root}/products`, body),
  updateProduct: (id: number, body: ProductInput) => put<Product>(`${root}/products/${id}`, body),
  deleteProduct: (id: number) => del<void>(`${root}/products/${id}`),
  categories: () => get<Category[]>(`${root}/categories`),
  createCategory: (body: { name: string; description: string }) => post<Category>(`${root}/categories`, body),
  updateCategory: (id: number, body: { name: string; description: string }) => put<Category>(`${root}/categories/${id}`, body),
  deleteCategory: (id: number) => del<void>(`${root}/categories/${id}`),
  myShop: () => get<Seller>(`${root}/sellers/me`),
  createShop: (body: { shopName: string; email: string }) => post<Seller>(`${root}/sellers`, body),
  updateShop: (id: number, body: { shopName: string; email: string }) => put<Seller>(`${root}/sellers/${id}`, body),
  sellers: () => get<Seller[]>(`${root}/sellers`),
  activateSeller: (id: number) => put<Seller>(`${root}/sellers/${id}/activate`, {}),
  suspendSeller: (id: number) => put<Seller>(`${root}/sellers/${id}/suspend`, {}),
  notifications: (sellerId: number) => get<SellerNotification[]>(`${root}/sellers/${sellerId}/notifications`),
  cart: (userId: string) => get<Cart>(`${root}/cart/${encodeURIComponent(userId)}`),
  addCartItem: (userId: string, body: { productId: number; quantity: number }) =>
    post<Cart>(`${root}/cart/${encodeURIComponent(userId)}/items`, body),
  removeCartItem: (userId: string, itemId: number) =>
    del<Cart>(`${root}/cart/${encodeURIComponent(userId)}/items/${itemId}`),
  checkout: (userId: string, body: { shippingAddress: string; paymentMethod: PaymentMethod }) =>
    post<Order>(`${root}/cart/${encodeURIComponent(userId)}/checkout`, body),
  myOrders: (userId: string) => get<Order[]>(`${root}/orders/user/${encodeURIComponent(userId)}`),
  order: (id: number) => get<Order>(`${root}/orders/${id}`),
  cancelOrder: (id: number) => put<Order>(`${root}/orders/${id}/cancel`, {}),
  sellerOrders: (sellerId: number) => get<SellerOrder[]>(`${root}/orders/seller/${sellerId}`),
  pay: (orderId: number) => post<Payment>(`${root}/payments/orders/${orderId}/pay`, {}),
  payment: (orderId: number) => get<Payment>(`${root}/payments/orders/${orderId}`),
  deliveryByOrder: (orderId: number) => get<Delivery>(`${root}/deliveries/orders/${orderId}`),
  deliveryByTracking: (trackingNumber: string) =>
    get<Delivery>(`${root}/deliveries/tracking/${encodeURIComponent(trackingNumber)}`),
  updateDelivery: (orderId: number, status: DeliveryStatus) =>
    put<Delivery>(`${root}/deliveries/orders/${orderId}/status`, { status }),
  coupons: () => get<Coupon[]>(`${root}/coupons`),
  myCoupons: (userId: string) => get<Coupon[]>(`${root}/coupons/user/${encodeURIComponent(userId)}`),
};
